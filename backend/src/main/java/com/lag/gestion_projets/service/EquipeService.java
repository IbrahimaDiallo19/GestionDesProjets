package com.lag.gestion_projets.service;

import com.lag.gestion_projets.dto.*;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class EquipeService {

  private final ProjetRepository projets;
  private final ProjetService projetService;
  private final EquipeRepository equipes;
  private final MembreEquipeRepository membres;
  private final UtilisateurRepository utilisateurs;

  public EquipeService(
    ProjetRepository projets,
    ProjetService projetService,
    EquipeRepository equipes,
    MembreEquipeRepository membres,
    UtilisateurRepository utilisateurs
  ) {
    this.projets = projets;
    this.projetService = projetService;
    this.equipes = equipes;
    this.membres = membres;
    this.utilisateurs = utilisateurs;
  }

  public EquipeDto.Tableau lister(Integer projet, Authentication auth) {
    var informations = projetService.consulter(projet, auth);
    List<HierarchieEquipes.Noeud> ordre = ordonner(
      equipes.findByProjet_IdProjetOrderByIdEquipeAsc(projet),
      projet
    );
    Map<Integer, List<EquipeDto.Membre>> index = new HashMap<>();
    Set<Integer> uniques = new HashSet<>();
    for (var m : membres.listerProjet(projet)) {
      index
        .computeIfAbsent(m.getIdEquipe(), k -> new ArrayList<>())
        .add(
          new EquipeDto.Membre(
            m.getIdEmploye(),
            m.getPrenom(),
            m.getNom(),
            m.getCourriel(),
            Boolean.TRUE.equals(m.getEstActif()),
            m.getCodeRole()
          )
        );
      uniques.add(m.getIdEmploye());
    }
    return new EquipeDto.Tableau(
      informations,
      ordre
        .stream()
        .map(n ->
          new EquipeDto.Reponse(
            n.equipe().getIdEquipe(),
            n.equipe().getNom(),
            n.equipe().getEquipeParente() == null
              ? null
              : n.equipe().getEquipeParente().getIdEquipe(),
            n.niveau(),
            List.copyOf(index.getOrDefault(n.equipe().getIdEquipe(), List.of()))
          )
        )
        .toList(),
      uniques.size()
    );
  }

  public EquipeDto.Reponse consulter(
    Integer projet,
    Integer equipe,
    Authentication auth
  ) {
    return reponse(projet, equipe, auth);
  }

  @Transactional
  public EquipeDto.Reponse creer(
    Integer projet,
    EquipeDto.Enregistrement demande,
    Authentication auth
  ) {
    Projet p = ecrire(projet, auth);
    String nom = nom(demande);
    Equipe parent = parent(projet, demande.idEquipeParente(), null);
    Equipe e = new Equipe();
    e.setProjet(p);
    e.setNom(nom);
    e.setEquipeParente(parent);
    equipes.saveAndFlush(e);
    return reponse(projet, e.getIdEquipe(), auth);
  }

  @Transactional
  public EquipeDto.Reponse modifier(
    Integer projet,
    Integer id,
    EquipeDto.Enregistrement demande,
    Authentication auth
  ) {
    ecrire(projet, auth);
    Equipe e = trouver(projet, id);
    String nom = nom(demande);
    Equipe parent = parent(projet, demande.idEquipeParente(), id);
    e.setNom(nom);
    e.setEquipeParente(parent);
    equipes.saveAndFlush(e);
    return reponse(projet, id, auth);
  }

  @Transactional
  public EquipeDto.Reponse ajouter(
    Integer projet,
    Integer id,
    Integer employe,
    Authentication auth
  ) {
    ecrire(projet, auth);
    trouver(projet, id);
    if (employe == null) throw erreur(
      HttpStatus.BAD_REQUEST,
      "Choisissez un employé."
    );
    Utilisateur u = utilisateurs
      .findByIdPourModification(employe)
      .orElseThrow(() ->
        erreur(HttpStatus.BAD_REQUEST, "Employé introuvable.")
      );
    if (
      !Boolean.TRUE.equals(u.getEstActif()) ||
      u.getRole() == null ||
      !"EMPLOYE".equals(u.getRole().getCodeRole())
    ) throw erreur(
      HttpStatus.BAD_REQUEST,
      "Seuls les employés actifs peuvent être ajoutés à une équipe."
    );
    var cle = new MembreEquipeId(id, employe);
    if (membres.existsById(cle)) throw erreur(
      HttpStatus.CONFLICT,
      "Cet employé appartient déjà à cette équipe."
    );
    membres.saveAndFlush(new MembreEquipe(id, employe));
    return reponse(projet, id, auth);
  }

  @Transactional
  public void retirer(
    Integer projet,
    Integer id,
    Integer employe,
    Authentication auth
  ) {
    ecrire(projet, auth);
    trouver(projet, id);
    membres.retirer(id, employe);
    // L'appartenance à une équipe et les affectations aux tâches sont indépendantes.
  }

  @Transactional
  public void supprimer(
    Integer projet,
    Integer id,
    EquipeDto.Suppression demande,
    Authentication auth
  ) {
    ecrire(projet, auth);
    Equipe e = trouver(projet, id);
    if (
      demande == null ||
      demande.confirmationNom() == null ||
      !e.getNom().equals(demande.confirmationNom().strip())
    ) throw erreur(
      HttpStatus.BAD_REQUEST,
      "Recopiez le nom exact de l'équipe pour confirmer sa suppression."
    );
    if (equipes.existsByEquipeParente_IdEquipe(id)) throw erreur(
      HttpStatus.CONFLICT,
      "Déplacez ou supprimez d'abord les sous-équipes. Aucun membre n'a été retiré."
    );
    membres.retirerEquipe(id);
    if (equipes.supprimer(id, projet) != 1) throw erreur(
      HttpStatus.CONFLICT,
      "L'équipe a changé. Actualisez la page."
    );
  }

  private Projet ecrire(Integer id, Authentication auth) {
    Projet p = projets
      .verrouillerParIdProjet(id)
      .orElseThrow(() -> erreur(HttpStatus.NOT_FOUND, "Projet introuvable."));
    if (!projetService.consulter(id, auth).modifiable()) throw erreur(
      HttpStatus.FORBIDDEN,
      "Ce projet est consultable en lecture seule."
    );
    return p;
  }

  private Equipe trouver(Integer projet, Integer id) {
    return equipes
      .findByIdEquipeAndProjet_IdProjet(id, projet)
      .orElseThrow(() ->
        erreur(HttpStatus.NOT_FOUND, "Équipe introuvable dans ce projet.")
      );
  }

  private Equipe parent(Integer projet, Integer id, Integer equipeActuelle) {
    List<Equipe> liste = equipes.findByProjet_IdProjetOrderByIdEquipeAsc(
      projet
    );
    ordonner(liste, projet);
    if (id == null) return null;
    Map<Integer, Equipe> index = new HashMap<>();
    liste.forEach(e -> index.put(e.getIdEquipe(), e));
    Equipe parent = index.get(id);
    if (parent == null) throw erreur(
      HttpStatus.BAD_REQUEST,
      "L'équipe parente doit appartenir au même projet."
    );
    for (
      Equipe courant = parent;
      courant != null;
      courant = courant.getEquipeParente()
    ) if (Objects.equals(courant.getIdEquipe(), equipeActuelle)) throw erreur(
      HttpStatus.BAD_REQUEST,
      "Une équipe ne peut pas devenir sa propre parente ni être placée sous l'une de ses sous-équipes."
    );
    return parent;
  }

  private List<HierarchieEquipes.Noeud> ordonner(
    List<Equipe> liste,
    Integer projet
  ) {
    try {
      return HierarchieEquipes.ordonner(liste, projet);
    } catch (IllegalStateException e) {
      throw erreur(HttpStatus.CONFLICT, e.getMessage());
    }
  }

  private String nom(EquipeDto.Enregistrement d) {
    if (d == null || d.nom() == null || d.nom().isBlank()) throw erreur(
      HttpStatus.BAD_REQUEST,
      "Le nom de l'équipe est obligatoire."
    );
    String n = d.nom().strip();
    if (n.codePointCount(0, n.length()) > 100) throw erreur(
      HttpStatus.BAD_REQUEST,
      "Le nom accepte au maximum 100 caractères."
    );
    return n;
  }

  private EquipeDto.Reponse reponse(
    Integer projet,
    Integer equipe,
    Authentication auth
  ) {
    return lister(projet, auth)
      .equipes()
      .stream()
      .filter(e -> e.idEquipe().equals(equipe))
      .findFirst()
      .orElseThrow(() ->
        erreur(HttpStatus.NOT_FOUND, "Équipe introuvable dans ce projet.")
      );
  }

  private ResponseStatusException erreur(HttpStatus code, String message) {
    return new ResponseStatusException(code, message);
  }
}
