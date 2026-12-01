package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.SuiviDto;
import com.lag.gestion_projets.entity.Projet;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.MesTachesRepository;
import com.lag.gestion_projets.repository.ProjetRepository;
import com.lag.gestion_projets.repository.SaisieTempsRepository;
import com.lag.gestion_projets.repository.UtilisateurRepository;

/**
 * Heures estimées, réelles, approuvées et écart des projets et des tâches
 * (L1.5). Le calcul lui-même est dans {@link CalculHeures}.
 */
@Service
@Transactional(readOnly = true)
public class SuiviHeuresService {

    private final ProjetRepository projetRepository;
    private final MesTachesRepository structureRepository;
    private final SaisieTempsRepository saisieRepository;
    private final UtilisateurRepository utilisateurRepository;

    public SuiviHeuresService(
            ProjetRepository projetRepository,
            MesTachesRepository structureRepository,
            SaisieTempsRepository saisieRepository,
            UtilisateurRepository utilisateurRepository) {

        this.projetRepository = projetRepository;
        this.structureRepository = structureRepository;
        this.saisieRepository = saisieRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    // ------------------------------------------------------------------
    // Calcul réutilisable (aussi par les autres services, L1.6)
    // ------------------------------------------------------------------

    /** Résultat du calcul pour un ensemble de projets. */
    public record Resultat(
        Map<Integer, CalculHeures.Valeurs> taches,
        Map<Integer, CalculHeures.Valeurs> projets,
        Map<Integer, List<CalculHeures.Noeud>> noeudsParProjet
    ) {
        public CalculHeures.Valeurs tache(Integer idTache) {
            return taches.get(idTache);
        }

        public CalculHeures.Valeurs projet(Integer idProjet) {
            return projets.getOrDefault(idProjet, VIDE);
        }
    }

    private static final CalculHeures.Valeurs VIDE = new CalculHeures.Valeurs(
        BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, false
    );

    /** Calcule les heures de toutes les tâches des projets donnés. */
    public Resultat calculer(Set<Integer> idsProjets) {
        if (idsProjets == null || idsProjets.isEmpty()) {
            return new Resultat(Map.of(), Map.of(), Map.of());
        }

        Map<Integer, List<CalculHeures.Noeud>> noeudsParProjet = new HashMap<>();
        List<CalculHeures.Noeud> tous = new ArrayList<>();

        for (MesTachesRepository.Noeud ligne
                : structureRepository.chargerStructure(idsProjets)) {

            CalculHeures.Noeud noeud = new CalculHeures.Noeud(
                ligne.getIdTache(),
                ligne.getIdTacheParente(),
                ligne.getHeuresEstimees()
            );

            tous.add(noeud);
            noeudsParProjet
                .computeIfAbsent(ligne.getIdProjet(), id -> new ArrayList<>())
                .add(noeud);
        }

        Map<Integer, CalculHeures.Saisies> saisies = saisieRepository
            .totaliserParTache(idsProjets)
            .stream()
            .collect(Collectors.toMap(
                SaisieTempsRepository.HeuresParTache::getIdTache,
                ligne -> new CalculHeures.Saisies(
                    ligne.getHeuresReelles(),
                    ligne.getHeuresApprouvees()
                )
            ));

        Map<Integer, CalculHeures.Valeurs> taches;

        try {
            taches = CalculHeures.calculer(tous, saisies);
        } catch (IllegalStateException exception) {
            throw refus(HttpStatus.CONFLICT, exception.getMessage());
        }

        Map<Integer, CalculHeures.Valeurs> projets = new HashMap<>();

        for (var entree : noeudsParProjet.entrySet()) {
            projets.put(
                entree.getKey(),
                CalculHeures.totalRacines(entree.getValue(), taches)
            );
        }

        return new Resultat(taches, projets, noeudsParProjet);
    }

    // ------------------------------------------------------------------
    // API (gestionnaire et administrateur)
    // ------------------------------------------------------------------

    /** Heures de tous les projets visibles (hors modèles). */
    public List<SuiviDto.Projet> projets(
            Authentication authentication,
            boolean mesProjets) {

        Utilisateur acteur = acteurConnecte(authentication);

        List<Projet> projets = projetRepository
            .trouverProjetsAvecGestionnaire()
            .stream()
            .filter(projet -> !mesProjets || Objects.equals(
                projet.getGestionnaire().getIdUtilisateur(),
                acteur.getIdUtilisateur()
            ))
            .toList();

        Resultat resultat = calculer(
            projets.stream().map(Projet::getIdProjet).collect(Collectors.toSet())
        );

        return projets.stream()
            .map(projet -> projet(projet, resultat.projet(projet.getIdProjet())))
            .toList();
    }

    /** Heures d'un projet et de chacune de ses tâches. */
    public SuiviDto.ProjetDetail projet(
            Integer idProjet,
            Authentication authentication) {

        acteurConnecte(authentication);

        Projet projet = projetRepository.findById(idProjet)
            .filter(trouve -> !Boolean.TRUE.equals(trouve.getEstTemplate()))
            .orElseThrow(() -> refus(HttpStatus.NOT_FOUND, "Projet introuvable."));

        Resultat resultat = calculer(Set.of(idProjet));

        List<SuiviDto.Tache> taches = resultat.noeudsParProjet()
            .getOrDefault(idProjet, List.of())
            .stream()
            .sorted(Comparator.comparing(CalculHeures.Noeud::idTache))
            .map(noeud -> {
                CalculHeures.Valeurs valeurs = resultat.tache(noeud.idTache());

                return new SuiviDto.Tache(
                    noeud.idTache(),
                    noeud.idTacheParente(),
                    valeurs.estimees(),
                    valeurs.reelles(),
                    valeurs.approuvees(),
                    valeurs.ecart(),
                    valeurs.finale()
                );
            })
            .toList();

        return new SuiviDto.ProjetDetail(
            projet(projet, resultat.projet(idProjet)),
            taches
        );
    }

    // ------------------------------------------------------------------
    // Outils
    // ------------------------------------------------------------------

    private SuiviDto.Projet projet(
            Projet projet,
            CalculHeures.Valeurs valeurs) {

        BigDecimal budget = projet.getHeuresEstimeesTotales() == null
            ? BigDecimal.ZERO
            : projet.getHeuresEstimeesTotales();

        return new SuiviDto.Projet(
            projet.getIdProjet(),
            projet.getCodeProjet(),
            projet.getTitre(),
            projet.getStatutProjet(),
            budget,
            valeurs.estimees(),
            valeurs.reelles(),
            valeurs.approuvees(),
            valeurs.ecart(),
            valeurs.reelles().subtract(budget)
        );
    }

    private Utilisateur acteurConnecte(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw refus(HttpStatus.UNAUTHORIZED, "Connexion requise.");
        }

        Utilisateur acteur = utilisateurRepository
            .findByCourriel(authentication.getName())
            .orElseThrow(() -> refus(HttpStatus.UNAUTHORIZED, "Compte introuvable."));

        String role = acteur.getRole() == null ? "" : acteur.getRole().getCodeRole();

        if (!Boolean.TRUE.equals(acteur.getEstActif())
                || !("ADMIN".equals(role) || "GESTIONNAIRE".equals(role))) {

            throw refus(
                HttpStatus.FORBIDDEN,
                "Le suivi des heures est réservé aux gestionnaires et administrateurs."
            );
        }

        return acteur;
    }

    private static ResponseStatusException refus(HttpStatus statut, String message) {
        return new ResponseStatusException(statut, message);
    }
}
