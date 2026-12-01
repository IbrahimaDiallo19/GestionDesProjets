package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.ApprobationDto;
import com.lag.gestion_projets.entity.FeuilleTemps;
import com.lag.gestion_projets.entity.SaisieTemps;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.FeuilleTempsRepository;
import com.lag.gestion_projets.repository.SaisieTempsRepository;
import com.lag.gestion_projets.repository.UtilisateurRepository;

/**
 * Approbation et rejet des feuilles de temps par le gestionnaire (L1.4, US-16).
 * Un gestionnaire ne traite que les feuilles de ses propres projets ;
 * seule une feuille soumise peut être approuvée ou rejetée.
 */
@Service
@Transactional(readOnly = true)
public class ApprobationService {

    private static final ZoneId FUSEAU =
        ZoneId.of("America/Toronto");

    private static final int LONGUEUR_MOTIF = 500;

    private final FeuilleTempsRepository feuilleRepository;
    private final SaisieTempsRepository saisieRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final FeuilleTempsService feuilleTempsService;

    public ApprobationService(
            FeuilleTempsRepository feuilleRepository,
            SaisieTempsRepository saisieRepository,
            UtilisateurRepository utilisateurRepository,
            FeuilleTempsService feuilleTempsService) {

        this.feuilleRepository = feuilleRepository;
        this.saisieRepository = saisieRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.feuilleTempsService = feuilleTempsService;
    }

    // ------------------------------------------------------------------
    // Consultation
    // ------------------------------------------------------------------

    /** Feuilles des projets du gestionnaire (sans les brouillons). */
    public List<ApprobationDto.Resume> lister(
            Authentication authentication) {

        Utilisateur gestionnaire = gestionnaireConnecte(authentication);

        List<FeuilleTemps> feuilles = feuilleRepository
            .trouverToutesPourGestionnaire(gestionnaire.getIdUtilisateur());

        if (feuilles.isEmpty()) {
            return List.of();
        }

        Set<Integer> ids = feuilles.stream()
            .map(FeuilleTemps::getIdFeuille)
            .collect(Collectors.toSet());

        Map<Integer, BigDecimal> totaux = saisieRepository
            .totaliserFeuilles(ids)
            .stream()
            .collect(Collectors.toMap(
                SaisieTempsRepository.TotalParFeuille::getIdFeuille,
                SaisieTempsRepository.TotalParFeuille::getTotal
            ));

        return feuilles.stream()
            .map(feuille -> new ApprobationDto.Resume(
                feuille.getIdFeuille(),
                feuille.getEmploye().getIdUtilisateur(),
                nomComplet(feuille.getEmploye()),
                feuille.getProjet().getIdProjet(),
                feuille.getProjet().getCodeProjet(),
                feuille.getProjet().getTitre(),
                feuille.getSemaineDebut(),
                feuille.getSemaineFin(),
                feuille.getStatutFeuille(),
                totaux.getOrDefault(feuille.getIdFeuille(), BigDecimal.ZERO),
                feuille.getDateSoumission(),
                feuille.getDateDecision()
            ))
            .toList();
    }

    /** Détail d'une feuille d'un projet du gestionnaire, avec les notes. */
    public ApprobationDto.Detail consulter(
            Integer idFeuille,
            Authentication authentication) {

        Utilisateur gestionnaire = gestionnaireConnecte(authentication);

        FeuilleTemps feuille = feuilleRepository.findById(idFeuille)
            .orElseThrow(this::introuvable);

        verifierResponsable(feuille, gestionnaire);

        return detail(feuille);
    }

    /** Nombre de feuilles soumises en attente (compteur du menu, L1.6). */
    public ApprobationDto.Compteur compter(
            Authentication authentication) {

        Utilisateur gestionnaire = gestionnaireConnecte(authentication);

        return new ApprobationDto.Compteur(
            feuilleRepository.compterSoumisesPourGestionnaire(
                gestionnaire.getIdUtilisateur()
            )
        );
    }

    // ------------------------------------------------------------------
    // Décisions
    // ------------------------------------------------------------------

    /** Approuve et verrouille définitivement la feuille et ses saisies. */
    @Transactional
    public ApprobationDto.Detail approuver(
            Integer idFeuille,
            Authentication authentication) {

        Utilisateur gestionnaire = gestionnaireConnecte(authentication);
        FeuilleTemps feuille = feuilleSoumise(idFeuille, gestionnaire);

        feuille.setStatutFeuille(FeuilleTemps.APPROUVEE);
        feuille.setApprobateur(gestionnaire);
        feuille.setDateDecision(LocalDateTime.now(FUSEAU));
        feuille.setMotifRejet(null);

        feuilleRepository.saveAndFlush(feuille);

        return detail(feuille);
    }

    /** Rejette la feuille avec un motif : elle redevient modifiable par l'employé. */
    @Transactional
    public ApprobationDto.Detail rejeter(
            Integer idFeuille,
            ApprobationDto.Rejet donnees,
            Authentication authentication) {

        Utilisateur gestionnaire = gestionnaireConnecte(authentication);

        String motif = donnees == null || donnees.motif() == null
            ? ""
            : donnees.motif().trim();

        if (motif.isEmpty()) {
            throw refus(
                HttpStatus.BAD_REQUEST,
                "Le motif du rejet est obligatoire : indiquez ce que l'employé doit corriger."
            );
        }

        if (motif.length() > LONGUEUR_MOTIF) {
            throw refus(
                HttpStatus.BAD_REQUEST,
                "Le motif ne doit pas dépasser " + LONGUEUR_MOTIF + " caractères."
            );
        }

        FeuilleTemps feuille = feuilleSoumise(idFeuille, gestionnaire);

        feuille.setStatutFeuille(FeuilleTemps.REJETEE);
        feuille.setApprobateur(gestionnaire);
        feuille.setDateDecision(LocalDateTime.now(FUSEAU));
        feuille.setMotifRejet(motif);

        feuilleRepository.saveAndFlush(feuille);

        return detail(feuille);
    }

    // ------------------------------------------------------------------
    // Règles
    // ------------------------------------------------------------------

    /**
     * Lit la feuille avec un verrou, puis vérifie que le gestionnaire en est
     * responsable et qu'elle est bien soumise. Deux décisions simultanées
     * sur la même feuille sont ainsi impossibles.
     */
    private FeuilleTemps feuilleSoumise(
            Integer idFeuille,
            Utilisateur gestionnaire) {

        FeuilleTemps feuille = feuilleRepository.verrouiller(idFeuille)
            .orElseThrow(this::introuvable);

        verifierResponsable(feuille, gestionnaire);

        if (!FeuilleTemps.SOUMISE.equals(feuille.getStatutFeuille())) {
            throw refus(
                HttpStatus.CONFLICT,
                switch (feuille.getStatutFeuille()) {
                    case FeuilleTemps.APPROUVEE ->
                        "Cette feuille est déjà approuvée et verrouillée.";
                    case FeuilleTemps.REJETEE ->
                        "Cette feuille a déjà été rejetée : elle attend la correction de l'employé.";
                    default ->
                        "Cette feuille n'est pas soumise : l'employé ne l'a pas encore envoyée.";
                }
            );
        }

        return feuille;
    }

    /** Un gestionnaire ne traite que les feuilles de ses propres projets (US-16). */
    private void verifierResponsable(
            FeuilleTemps feuille,
            Utilisateur gestionnaire) {

        Utilisateur responsable = feuille.getProjet().getGestionnaire();

        if (responsable == null
                || !responsable.getIdUtilisateur()
                    .equals(gestionnaire.getIdUtilisateur())) {

            // Même réponse qu'une feuille inexistante : on ne révèle rien.
            throw introuvable();
        }
    }

    private ApprobationDto.Detail detail(FeuilleTemps feuille) {
        List<SaisieTemps> saisies =
            saisieRepository.trouverParFeuille(feuille.getIdFeuille());

        Utilisateur employe = feuille.getEmploye();

        return new ApprobationDto.Detail(
            employe.getIdUtilisateur(),
            nomComplet(employe),
            employe.getCourriel(),
            feuilleTempsService.feuille(feuille, saisies),
            saisies.stream()
                .map(saisie -> new ApprobationDto.Saisie(
                    saisie.getDateTravail(),
                    saisie.getTache().getNomTache(),
                    saisie.getHeures(),
                    saisie.getNote()
                ))
                .toList(),
            FeuilleTemps.SOUMISE.equals(feuille.getStatutFeuille())
        );
    }

    // ------------------------------------------------------------------
    // Outils
    // ------------------------------------------------------------------

    private Utilisateur gestionnaireConnecte(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw refus(HttpStatus.UNAUTHORIZED, "Connexion requise.");
        }

        boolean autorise =
            authentication.getAuthorities().stream()
                .anyMatch(autorite ->
                    "ROLE_GESTIONNAIRE".equals(autorite.getAuthority())
                );

        if (!autorise) {
            throw refus(
                HttpStatus.FORBIDDEN,
                "Accès réservé à l'espace gestionnaire."
            );
        }

        Utilisateur gestionnaire = utilisateurRepository
            .findByCourriel(authentication.getName())
            .orElseThrow(() -> refus(
                HttpStatus.UNAUTHORIZED,
                "Compte introuvable."
            ));

        if (!Boolean.TRUE.equals(gestionnaire.getEstActif())
                || gestionnaire.getRole() == null
                || !"GESTIONNAIRE".equals(gestionnaire.getRole().getCodeRole())) {

            throw refus(
                HttpStatus.FORBIDDEN,
                "Le compte doit être un gestionnaire actif. Reconnectez-vous."
            );
        }

        return gestionnaire;
    }

    private static String nomComplet(Utilisateur utilisateur) {
        return utilisateur.getPrenom() + " " + utilisateur.getNom();
    }

    private ResponseStatusException introuvable() {
        return refus(
            HttpStatus.NOT_FOUND,
            "Feuille introuvable ou hors de vos projets."
        );
    }

    private static ResponseStatusException refus(
            HttpStatus statut,
            String message) {

        return new ResponseStatusException(statut, message);
    }
}
