package com.lag.gestion_projets.service;

import com.lag.gestion_projets.dto.CommentaireDto;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import java.time.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class CommentaireService {

  private final CommentaireRepository commentaires;
  private final TacheRepository taches;
  private final ProjetRepository projets;
  private final UtilisateurRepository utilisateurs;
  private final AffectationTacheRepository affectations;
  private final Clock horloge;

  public CommentaireService(
    CommentaireRepository commentaires,
    TacheRepository taches,
    ProjetRepository projets,
    UtilisateurRepository utilisateurs,
    AffectationTacheRepository affectations,
    Clock horloge
  ) {
    this.commentaires = commentaires;
    this.taches = taches;
    this.projets = projets;
    this.utilisateurs = utilisateurs;
    this.affectations = affectations;
    this.horloge = horloge;
  }

  private record Acces(Tache tache, Utilisateur acteur, boolean ecriture) {}

  public CommentaireDto.Fil lister(Integer id, Authentication auth) {
    var a = acces(id, auth, false);
    LocalDateTime maintenant = maintenant();
    return new CommentaireDto.Fil(
      id,
      a.tache().getNomTache(),
      a.ecriture(),
      commentaires
        .lister(id)
        .stream()
        .map(c -> reponse(c, a.acteur(), maintenant))
        .toList()
    );
  }

  @Transactional
  public CommentaireDto.Message creer(
    Integer id,
    CommentaireDto.Creation d,
    Authentication auth
  ) {
    var a = acces(id, auth, true);
    String texte = contenu(d == null ? null : d.contenu());
    Commentaire parent = null;
    if (d.idParent() != null) {
      parent = trouver(id, d.idParent());
      parent.setARecuReponse(true);
    }
    Commentaire c = new Commentaire();
    c.setTache(a.tache());
    c.setAuteur(a.acteur());
    c.setParent(parent);
    c.setContenu(texte);
    c.setDatePublication(maintenant());
    commentaires.saveAndFlush(c);
    return reponse(c, a.acteur(), maintenant());
  }

  @Transactional
  public CommentaireDto.Message modifier(
    Integer id,
    Integer message,
    CommentaireDto.Modification d,
    Authentication auth
  ) {
    var a = acces(id, auth, true);
    Commentaire c = trouver(id, message);
    autoriserCorrection(c, a.acteur());
    c.setContenu(contenu(d == null ? null : d.contenu()));
    c.setDateModification(maintenant());
    commentaires.flush();
    return reponse(c, a.acteur(), maintenant());
  }

  @Transactional
  public void supprimer(Integer id, Integer message, Authentication auth) {
    var a = acces(id, auth, true);
    Commentaire c = trouver(id, message);
    autoriserCorrection(c, a.acteur());
    commentaires.delete(c);
    commentaires.flush();
  }

  private Acces acces(Integer id, Authentication auth, boolean ecrire) {
    if (auth == null || !auth.isAuthenticated()) throw erreur(
      HttpStatus.UNAUTHORIZED,
      "Reconnectez-vous."
    );
    Utilisateur u = utilisateurs
      .findByCourriel(auth.getName())
      .orElseThrow(() ->
        erreur(HttpStatus.UNAUTHORIZED, "Compte introuvable.")
      );
    String role = u.getRole() == null ? "" : u.getRole().getCodeRole();
    if (
      !Boolean.TRUE.equals(u.getEstActif()) ||
      !Set.of("ADMIN", "GESTIONNAIRE", "EMPLOYE").contains(role) ||
      auth
        .getAuthorities()
        .stream()
        .noneMatch(x -> ("ROLE_" + role).equals(x.getAuthority()))
    ) throw erreur(
      HttpStatus.FORBIDDEN,
      "Compte ou rôle modifié. Reconnectez-vous."
    );
    Tache t = taches
      .findById(id)
      .orElseThrow(() -> erreur(HttpStatus.NOT_FOUND, "Tâche introuvable."));
    if (ecrire) {
      projets
        .verrouillerParIdProjet(t.getProjet().getIdProjet())
        .orElseThrow(() -> erreur(HttpStatus.NOT_FOUND, "Projet introuvable."));
      t = taches
        .findById(id)
        .orElseThrow(() -> erreur(HttpStatus.NOT_FOUND, "Tâche introuvable."));
    }
    if (Boolean.TRUE.equals(t.getProjet().getEstTemplate())) throw erreur(
      HttpStatus.NOT_FOUND,
      "Les modèles ne possèdent pas de discussion."
    );
    boolean affecte =
      role.equals("EMPLOYE") &&
      affectations.existsByIdTacheAndIdEmploye(id, u.getIdUtilisateur());
    if (role.equals("EMPLOYE") && !affecte) throw erreur(
      HttpStatus.NOT_FOUND,
      "Tâche introuvable ou non affectée à votre compte."
    );
    boolean autorise =
      role.equals("ADMIN") ||
      affecte ||
      (role.equals("GESTIONNAIRE") &&
        Objects.equals(
          u.getIdUtilisateur(),
          t.getProjet().getGestionnaire().getIdUtilisateur()
        ));
    if (ecrire && !autorise) throw erreur(
      HttpStatus.FORBIDDEN,
      "Vous pouvez uniquement consulter les échanges de ce projet."
    );
    return new Acces(t, u, autorise);
  }

  private Commentaire trouver(Integer tache, Integer id) {
    return commentaires
      .findByIdCommentaireAndTache_IdTache(id, tache)
      .orElseThrow(() ->
        erreur(
          HttpStatus.NOT_FOUND,
          "Commentaire introuvable dans cette tâche."
        )
      );
  }

  private boolean modifiable(Commentaire c, Utilisateur u, LocalDateTime date) {
    return (
      Objects.equals(c.getAuteur().getIdUtilisateur(), u.getIdUtilisateur()) &&
      !c.isARecuReponse() &&
      !date.isBefore(c.getDatePublication()) &&
      date.isBefore(c.getDatePublication().plusMinutes(20))
    );
  }

  private void autoriserCorrection(Commentaire c, Utilisateur u) {
    if (
      !Objects.equals(c.getAuteur().getIdUtilisateur(), u.getIdUtilisateur())
    ) throw erreur(
      HttpStatus.FORBIDDEN,
      "Seul l'auteur peut corriger ou supprimer son commentaire."
    );
    if (
      !modifiable(c, u, maintenant()) ||
      commentaires.existsByParent_IdCommentaire(c.getIdCommentaire())
    ) throw erreur(
      HttpStatus.CONFLICT,
      "Ce commentaire a reçu une réponse ou son délai de 20 minutes est écoulé. Publiez une nouvelle correction."
    );
  }

  private CommentaireDto.Message reponse(
    Commentaire c,
    Utilisateur u,
    LocalDateTime now
  ) {
    return new CommentaireDto.Message(
      c.getIdCommentaire(),
      c.getParent() == null ? null : c.getParent().getIdCommentaire(),
      c.getAuteur().getIdUtilisateur(),
      c.getAuteur().getPrenom(),
      c.getAuteur().getNom(),
      c.getContenu(),
      c.getDatePublication().atOffset(ZoneOffset.UTC),
      c.getDateModification() == null
        ? null
        : c.getDateModification().atOffset(ZoneOffset.UTC),
      c.getDatePublication().plusMinutes(20).atOffset(ZoneOffset.UTC),
      modifiable(c, u, now),
      c.isARecuReponse()
    );
  }

  private LocalDateTime maintenant() {
    return LocalDateTime.ofInstant(horloge.instant(), ZoneOffset.UTC);
  }

  private String contenu(String s) {
    if (s == null || s.isBlank() || s.length() > 4000) throw erreur(
      HttpStatus.BAD_REQUEST,
      "Saisissez un commentaire de 1 à 4 000 caractères."
    );
    return s.strip();
  }

  private ResponseStatusException erreur(HttpStatus s, String m) {
    return new ResponseStatusException(s, m);
  }
}
