package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.Locale;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.ProjetDto;
import com.lag.gestion_projets.entity.Projet;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.ProjetRepository;
import com.lag.gestion_projets.repository.UtilisateurRepository;

@Service
@Transactional(readOnly = true)
public class ProjetService {

    private static final Set<String> STATUTS = Set.of(
        "ACTIF",
        "EN_ATTENTE",
        "COMPLETE"
    );

    private static final BigDecimal BUDGET_MAXIMUM =
        new BigDecimal("999999.99");

    private final ProjetRepository projetRepository;
    private final UtilisateurRepository utilisateurRepository;

    public ProjetService(
            ProjetRepository projetRepository,
            UtilisateurRepository utilisateurRepository) {

        this.projetRepository = projetRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    public List<ProjetDto.Reponse> lister(
            Authentication authentication,
            boolean mesProjets) {

        Utilisateur acteur = utilisateurConnecte(authentication);

        return projetRepository.trouverProjetsAvecGestionnaire()
            .stream()
            .filter(projet ->
                !mesProjets ||
                Objects.equals(
                    projet.getGestionnaire().getIdUtilisateur(),
                    acteur.getIdUtilisateur()
                )
            )
            .map(projet -> versReponse(projet, acteur))
            .toList();
    }

    public ProjetDto.Reponse consulter(
            Integer idProjet,
            Authentication authentication) {

        Utilisateur acteur = utilisateurConnecte(authentication);
        Projet projet = trouverProjet(idProjet);

        return versReponse(projet, acteur);
    }

    @Transactional
    public ProjetDto.Reponse creer(
            ProjetDto.Enregistrement donnees,
            Authentication authentication) {

        Utilisateur acteur = utilisateurConnecte(authentication);

        if (donnees == null) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Les informations du projet sont obligatoires."
            );
        }

        String code = genererCodeProjet();

        Projet projet = new Projet();

        projet.setCodeProjet(code);
        projet.setEstTemplate(false);

        if (estAdministrateur(acteur)) {
            // L'administration peut désigner le responsable.
            projet.setGestionnaire(
                trouverGestionnaireActif(donnees.idGestionnaire())
            );
        } else {
            // US-01 : le gestionnaire connecté devient responsable.
            if (donnees.idGestionnaire() != null &&
                    !Objects.equals(
                        donnees.idGestionnaire(),
                        acteur.getIdUtilisateur()
                    )) {

                throw erreur(
                    HttpStatus.FORBIDDEN,
                    "Le responsable est automatiquement le gestionnaire connecté."
                );
            }

            projet.setGestionnaire(acteur);
        }

        renseignerProprietes(projet, donnees);

        Projet enregistre = projetRepository.saveAndFlush(projet);

        return versReponse(enregistre, acteur);
    }

    @Transactional
    public ProjetDto.Reponse modifier(
            Integer idProjet,
            ProjetDto.Enregistrement donnees,
            Authentication authentication) {

        Utilisateur acteur = utilisateurConnecte(authentication);
        Projet projet = projetRepository.verrouillerParIdProjet(idProjet)
            .filter(p -> !Boolean.TRUE.equals(p.getEstTemplate()))
            .orElseThrow(() -> erreur(HttpStatus.NOT_FOUND, "Projet introuvable."));

        if (!peutModifier(projet, acteur)) {
            throw erreur(
                HttpStatus.FORBIDDEN,
                "Ce projet est consultable en lecture seule."
            );
        }

        if (donnees == null) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Les informations du projet sont obligatoires."
            );
        }

        // US-02 : le code est fixe après la création.
        if (donnees.codeProjet() != null &&
                !projet.getCodeProjet().equals(
                    donnees.codeProjet().strip()
                )) {

            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Le code d'un projet ne peut pas être modifié."
            );
        }

        Integer responsableActuel =
            projet.getGestionnaire().getIdUtilisateur();

        if (donnees.idGestionnaire() != null &&
                !Objects.equals(
                    donnees.idGestionnaire(),
                    responsableActuel
                )) {

            // Le transfert de responsabilité n'est pas traité ici.
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "La modification du responsable n'est pas disponible dans cette opération."
            );
        }

        renseignerProprietes(projet, donnees);

        Projet enregistre = projetRepository.saveAndFlush(projet);

        return versReponse(enregistre, acteur);
    }

    private Utilisateur utilisateurConnecte(
            Authentication authentication) {

        if (authentication == null ||
                !authentication.isAuthenticated()) {

            throw erreur(
                HttpStatus.UNAUTHORIZED,
                "Une connexion est nécessaire."
            );
        }

        Utilisateur utilisateur = utilisateurRepository
            .findByCourriel(authentication.getName())
            .orElseThrow(() -> erreur(
                HttpStatus.UNAUTHORIZED,
                "Le compte connecté est introuvable."
            ));

        if (!Boolean.TRUE.equals(utilisateur.getEstActif())) {
            throw erreur(
                HttpStatus.FORBIDDEN,
                "Ce compte est désactivé."
            );
        }

        String role = codeRole(utilisateur);

        if (!"ADMIN".equals(role) &&
                !"GESTIONNAIRE".equals(role)) {

            throw erreur(
                HttpStatus.FORBIDDEN,
                "L'accès aux projets est réservé aux gestionnaires et administrateurs."
            );
        }

        return utilisateur;
    }

    private Utilisateur trouverGestionnaireActif(
            Integer idGestionnaire) {

        if (idGestionnaire == null) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "L'administrateur doit désigner un gestionnaire responsable."
            );
        }

        Utilisateur gestionnaire = utilisateurRepository
            .findById(idGestionnaire)
            .orElseThrow(() -> erreur(
                HttpStatus.BAD_REQUEST,
                "Le gestionnaire choisi est introuvable."
            ));

        if (!Boolean.TRUE.equals(gestionnaire.getEstActif()) ||
                !"GESTIONNAIRE".equals(codeRole(gestionnaire))) {

            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Le responsable doit être un gestionnaire actif."
            );
        }

        return gestionnaire;
    }

    private Projet trouverProjet(Integer idProjet) {
        Projet projet = projetRepository.findById(idProjet)
            .orElseThrow(() -> erreur(
                HttpStatus.NOT_FOUND,
                "Projet introuvable."
            ));

        if (Boolean.TRUE.equals(projet.getEstTemplate())) {
            throw erreur(
                HttpStatus.NOT_FOUND,
                "Projet introuvable."
            );
        }

        return projet;
    }

    private void renseignerProprietes(
            Projet projet,
            ProjetDto.Enregistrement donnees) {

        String titre = verifierTexte(
            donnees.titre(),
            "Le nom du projet",
            100
        );

        BigDecimal budget = donnees.heuresEstimeesTotales();

        if (budget == null ||
                budget.signum() < 0 ||
                budget.compareTo(BUDGET_MAXIMUM) > 0) {

            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Le budget doit être compris entre 0 et 999999,99 heures."
            );
        }

        try {
            budget = budget.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Le budget accepte au maximum deux décimales."
            );
        }

        if (donnees.dateDebut() == null ||
                donnees.dateEcheance() == null) {

            throw erreur(
                HttpStatus.BAD_REQUEST,
                "La date de début et l'échéance sont obligatoires."
            );
        }

        if (!donnees.dateEcheance().isAfter(donnees.dateDebut())) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "La date de fin doit être strictement postérieure à la date de début."
            );
}

        String statut = donnees.statutProjet();

        if (statut == null || !STATUTS.contains(statut)) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Le statut doit être ACTIF, EN_ATTENTE ou COMPLETE."
            );
        }

        String description = donnees.description();

        if (description != null &&
                description.getBytes(StandardCharsets.UTF_8).length > 65535) {

            throw erreur(
                HttpStatus.BAD_REQUEST,
                "La description est trop longue."
            );
        }

        projet.setTitre(titre);
        projet.setDescription(description);
        projet.setHeuresEstimeesTotales(budget);
        projet.setDateDebut(donnees.dateDebut());
        projet.setDateEcheance(donnees.dateEcheance());
        projet.setStatutProjet(statut);
    }

    private String verifierTexte(
            String valeur,
            String nomChamp,
            int longueurMaximale) {

        if (valeur == null || valeur.isBlank()) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                nomChamp + " est obligatoire."
            );
        }

        String resultat = valeur.strip();

        if (resultat.codePointCount(0, resultat.length())
                > longueurMaximale) {

            throw erreur(
                HttpStatus.BAD_REQUEST,
                nomChamp + " dépasse " +
                    longueurMaximale + " caractères."
            );
        }

        return resultat;
    }

    private boolean peutModifier(
            Projet projet,
            Utilisateur acteur) {

        return estAdministrateur(acteur) ||
            Objects.equals(
                projet.getGestionnaire().getIdUtilisateur(),
                acteur.getIdUtilisateur()
            );
    }

    private boolean estAdministrateur(Utilisateur utilisateur) {
        return "ADMIN".equals(codeRole(utilisateur));
    }

    private String codeRole(Utilisateur utilisateur) {
        return utilisateur.getRole() == null
            ? ""
            : utilisateur.getRole().getCodeRole();
    }

    private ProjetDto.Reponse versReponse(
            Projet projet,
            Utilisateur acteur) {

        Utilisateur gestionnaire = projet.getGestionnaire();

        return new ProjetDto.Reponse(
            projet.getIdProjet(),
            projet.getCodeProjet(),
            projet.getTitre(),
            projet.getDescription(),
            projet.getHeuresEstimeesTotales(),
            projet.getDateDebut(),
            projet.getDateEcheance(),
            projet.getStatutProjet(),
            gestionnaire.getIdUtilisateur(),
            gestionnaire.getPrenom(),
            gestionnaire.getNom(),
            peutModifier(projet, acteur)
        );
    }

    private ResponseStatusException erreur(
            HttpStatus statut,
            String message) {

        return new ResponseStatusException(statut, message);
    }

    private String genererCodeProjet() {
    String code;

    do {
        code = "PRJ-" + UUID.randomUUID()
            .toString()
            .replace("-", "")
            .substring(0, 16)
            .toUpperCase(Locale.ROOT);

    } while (projetRepository.existsByCodeProjet(code));

    return code;
    }
}