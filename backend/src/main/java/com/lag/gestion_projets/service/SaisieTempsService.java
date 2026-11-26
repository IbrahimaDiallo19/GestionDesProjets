package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.SaisieTempsDto;
import com.lag.gestion_projets.entity.FeuilleTemps;
import com.lag.gestion_projets.entity.Projet;
import com.lag.gestion_projets.entity.SaisieTemps;
import com.lag.gestion_projets.entity.Tache;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.AffectationTacheRepository;
import com.lag.gestion_projets.repository.FeuilleTempsRepository;
import com.lag.gestion_projets.repository.MesTachesRepository;
import com.lag.gestion_projets.repository.SaisieTempsRepository;
import com.lag.gestion_projets.repository.TacheRepository;
import com.lag.gestion_projets.repository.UtilisateurRepository;

/**
 * Saisie des heures par l'employé (L1.2, US-13 et US-14).
 * Toutes les règles sont vérifiées ici, côté serveur.
 */
@Service
@Transactional(readOnly = true)
public class SaisieTempsService {

    private static final ZoneId FUSEAU =
        ZoneId.of("America/Toronto");

    private static final BigDecimal MAXIMUM_JOUR =
        new BigDecimal("24");

    private static final int LONGUEUR_NOTE = 255;

    // Les saisies récentes couvrent les 60 derniers jours.
    private static final int JOURS_RECENTS = 60;

    private static final DateTimeFormatter FORMAT_DATE =
        DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.CANADA_FRENCH);

    private final SaisieTempsRepository saisieRepository;
    private final FeuilleTempsRepository feuilleRepository;
    private final TacheRepository tacheRepository;
    private final AffectationTacheRepository affectationRepository;
    private final MesTachesRepository mesTachesRepository;
    private final UtilisateurRepository utilisateurRepository;

    public SaisieTempsService(
            SaisieTempsRepository saisieRepository,
            FeuilleTempsRepository feuilleRepository,
            TacheRepository tacheRepository,
            AffectationTacheRepository affectationRepository,
            MesTachesRepository mesTachesRepository,
            UtilisateurRepository utilisateurRepository) {

        this.saisieRepository = saisieRepository;
        this.feuilleRepository = feuilleRepository;
        this.tacheRepository = tacheRepository;
        this.affectationRepository = affectationRepository;
        this.mesTachesRepository = mesTachesRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    // ------------------------------------------------------------------
    // Lecture
    // ------------------------------------------------------------------

    /** Tâches qui acceptent des heures : affectées, finales et non terminées. */
    public List<SaisieTempsDto.TacheSaisissable> tachesSaisissables(
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);

        List<Tache> affectees =
            mesTachesRepository.trouverTachesAffectees(
                employe.getIdUtilisateur()
            );

        if (affectees.isEmpty()) {
            return List.of();
        }

        Set<Integer> projets = affectees.stream()
            .map(tache -> tache.getProjet().getIdProjet())
            .collect(Collectors.toSet());

        // Une tâche qui a des sous-tâches n'accepte pas d'heures.
        Set<Integer> parents = mesTachesRepository
            .chargerStructure(projets)
            .stream()
            .map(MesTachesRepository.Noeud::getIdTacheParente)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());

        LocalDate aujourdHui = LocalDate.now(FUSEAU);

        return affectees.stream()
            .filter(tache -> !parents.contains(tache.getIdTache()))
            .filter(tache -> !"TERMINEE".equals(tache.getStatutTache()))
            .map(tache -> new SaisieTempsDto.TacheSaisissable(
                tache.getIdTache(),
                tache.getNomTache(),
                tache.getProjet().getIdProjet(),
                tache.getProjet().getCodeProjet(),
                tache.getProjet().getTitre(),
                tache.getDateEcheance(),
                // Un retard est signalé sans bloquer la saisie (US-13).
                tache.getDateEcheance() != null
                    && tache.getDateEcheance().isBefore(aujourdHui)
            ))
            .toList();
    }

    /** Saisies des 60 derniers jours de l'employé connecté, tous projets. */
    public List<SaisieTempsDto.Reponse> lister(
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);
        LocalDate aujourdHui = LocalDate.now(FUSEAU);

        return saisieRepository.trouverPourEmploye(
                employe.getIdUtilisateur(),
                aujourdHui.minusDays(JOURS_RECENTS),
                aujourdHui
            )
            .stream()
            .map(this::reponse)
            .toList();
    }

    /**
     * Heures saisies par l'employé connecté sur chacune de ses tâches
     * affectées. Pour une tâche parente, ses heures de toute la branche (L1.6).
     */
    public List<SaisieTempsDto.MesHeures> mesHeures(
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);

        List<Tache> affectees =
            mesTachesRepository.trouverTachesAffectees(
                employe.getIdUtilisateur()
            );

        if (affectees.isEmpty()) {
            return List.of();
        }

        Set<Integer> projets = affectees.stream()
            .map(tache -> tache.getProjet().getIdProjet())
            .collect(Collectors.toSet());

        List<CalculHeures.Noeud> noeuds = mesTachesRepository
            .chargerStructure(projets)
            .stream()
            .map(ligne -> new CalculHeures.Noeud(
                ligne.getIdTache(),
                ligne.getIdTacheParente(),
                ligne.getHeuresEstimees()
            ))
            .toList();

        java.util.Map<Integer, CalculHeures.Saisies> saisies = saisieRepository
            .totaliserParTachePourEmploye(employe.getIdUtilisateur())
            .stream()
            .collect(Collectors.toMap(
                SaisieTempsRepository.HeuresParTache::getIdTache,
                ligne -> new CalculHeures.Saisies(
                    ligne.getHeuresReelles(),
                    ligne.getHeuresApprouvees()
                )
            ));

        java.util.Map<Integer, CalculHeures.Valeurs> valeurs;

        try {
            valeurs = CalculHeures.calculer(noeuds, saisies);
        } catch (IllegalStateException exception) {
            throw refus(HttpStatus.CONFLICT, exception.getMessage());
        }

        return affectees.stream()
            .filter(tache -> valeurs.containsKey(tache.getIdTache()))
            .map(tache -> new SaisieTempsDto.MesHeures(
                tache.getIdTache(),
                valeurs.get(tache.getIdTache()).reelles(),
                valeurs.get(tache.getIdTache()).approuvees()
            ))
            .toList();
    }

    // ------------------------------------------------------------------
    // Écriture
    // ------------------------------------------------------------------

    @Transactional
    public SaisieTempsDto.Reponse creer(
            SaisieTempsDto.Enregistrement donnees,
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);
        Valide valide = valider(donnees, employe);

        FeuilleTemps feuille = feuilleModifiable(
            employe,
            valide.tache().getProjet(),
            valide.dateTravail()
        );

        verifierTotalJournee(employe, valide, null);

        SaisieTemps saisie = new SaisieTemps();
        saisie.setFeuille(feuille);
        appliquer(saisie, valide);

        return reponse(saisieRepository.save(saisie));
    }

    @Transactional
    public SaisieTempsDto.Reponse modifier(
            Integer idSaisie,
            SaisieTempsDto.Enregistrement donnees,
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);
        SaisieTemps saisie = saisieModifiable(idSaisie, employe);
        Valide valide = valider(donnees, employe);

        FeuilleTemps ancienne = saisie.getFeuille();

        // Un changement de date ou de tâche peut déplacer la saisie
        // vers la feuille d'une autre semaine ou d'un autre projet.
        FeuilleTemps feuille = feuilleModifiable(
            employe,
            valide.tache().getProjet(),
            valide.dateTravail()
        );

        verifierTotalJournee(employe, valide, saisie.getIdSaisie());

        saisie.setFeuille(feuille);
        appliquer(saisie, valide);
        saisieRepository.saveAndFlush(saisie);

        if (!ancienne.getIdFeuille().equals(feuille.getIdFeuille())) {
            retirerSiVide(ancienne);
        }

        return reponse(saisie);
    }

    @Transactional
    public void supprimer(
            Integer idSaisie,
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);
        SaisieTemps saisie = saisieModifiable(idSaisie, employe);
        FeuilleTemps feuille = saisie.getFeuille();

        saisieRepository.delete(saisie);
        saisieRepository.flush();

        retirerSiVide(feuille);
    }

    // ------------------------------------------------------------------
    // Règles
    // ------------------------------------------------------------------

    private record Valide(
        Tache tache,
        LocalDate dateTravail,
        BigDecimal heures,
        String note
    ) {
    }

    private Valide valider(
            SaisieTempsDto.Enregistrement donnees,
            Utilisateur employe) {

        if (donnees == null || donnees.idTache() == null) {
            throw refus(HttpStatus.BAD_REQUEST, "Choisissez une tâche.");
        }

        LocalDate date = donnees.dateTravail();

        if (date == null) {
            throw refus(HttpStatus.BAD_REQUEST, "La date est obligatoire.");
        }

        if (date.isAfter(LocalDate.now(FUSEAU))) {
            throw refus(
                HttpStatus.BAD_REQUEST,
                "Les heures ne peuvent pas être saisies pour une date future."
            );
        }

        BigDecimal heures = donnees.heures();

        if (heures == null
                || heures.signum() <= 0
                || heures.compareTo(MAXIMUM_JOUR) > 0
                || heures.stripTrailingZeros().scale() > 2) {

            throw refus(
                HttpStatus.BAD_REQUEST,
                "La durée doit être comprise entre 0,01 et 24 heures, "
                    + "avec au plus deux décimales."
            );
        }

        String note = donnees.note() == null
            ? ""
            : donnees.note().trim();

        if (note.isEmpty()) {
            throw refus(
                HttpStatus.BAD_REQUEST,
                "La note est obligatoire : décrivez le travail effectué."
            );
        }

        if (note.length() > LONGUEUR_NOTE) {
            throw refus(
                HttpStatus.BAD_REQUEST,
                "La note ne doit pas dépasser " + LONGUEUR_NOTE + " caractères."
            );
        }

        Tache tache = tacheRepository.findById(donnees.idTache())
            .filter(trouvee -> !Boolean.TRUE.equals(
                trouvee.getProjet().getEstTemplate()
            ))
            .orElseThrow(() -> refus(
                HttpStatus.NOT_FOUND,
                "Tâche introuvable."
            ));

        if (!affectationRepository.existsByIdTacheAndIdEmploye(
                tache.getIdTache(),
                employe.getIdUtilisateur())) {

            throw refus(
                HttpStatus.FORBIDDEN,
                "Cette tâche ne vous est pas affectée."
            );
        }

        if (tacheRepository.existsByTacheParente_IdTache(tache.getIdTache())) {
            throw refus(
                HttpStatus.CONFLICT,
                "Les heures se saisissent uniquement sur une tâche finale "
                    + "(sans sous-tâches)."
            );
        }

        if ("TERMINEE".equals(tache.getStatutTache())) {
            throw refus(
                HttpStatus.CONFLICT,
                "Cette tâche est terminée : elle n'accepte plus de saisie de temps."
            );
        }

        return new Valide(tache, date, heures, note);
    }

    /** Trouve ou crée la feuille de la semaine, et vérifie qu'elle accepte des saisies. */
    private FeuilleTemps feuilleModifiable(
            Utilisateur employe,
            Projet projet,
            LocalDate dateTravail) {

        LocalDate lundi = dateTravail.with(
            TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)
        );

        FeuilleTemps feuille = feuilleRepository
            .findByEmploye_IdUtilisateurAndProjet_IdProjetAndSemaineDebut(
                employe.getIdUtilisateur(),
                projet.getIdProjet(),
                lundi
            )
            .orElseGet(() -> feuilleRepository.saveAndFlush(
                new FeuilleTemps(employe, projet, lundi)
            ));

        if (!feuille.estModifiable()) {
            throw refus(
                HttpStatus.CONFLICT,
                "La feuille du projet " + projet.getCodeProjet()
                    + " pour la semaine du " + lundi.format(FORMAT_DATE)
                    + " est " + libelle(feuille.getStatutFeuille())
                    + " : aucune saisie n'y est possible."
            );
        }

        return feuille;
    }

    /** Une saisie de l'employé connecté, sur une feuille encore modifiable (US-14). */
    private SaisieTemps saisieModifiable(
            Integer idSaisie,
            Utilisateur employe) {

        // La feuille est verrouillée : elle ne peut pas être soumise
        // ou approuvée pendant la modification.
        SaisieTemps saisie = saisieRepository.verrouillerAvecFeuille(idSaisie)
            .filter(trouvee -> trouvee.getFeuille().getEmploye()
                .getIdUtilisateur()
                .equals(employe.getIdUtilisateur()))
            .orElseThrow(() -> refus(
                HttpStatus.NOT_FOUND,
                "Saisie introuvable."
            ));

        if (!saisie.getFeuille().estModifiable()) {
            throw refus(
                HttpStatus.CONFLICT,
                "Cette saisie appartient à une feuille "
                    + libelle(saisie.getFeuille().getStatutFeuille())
                    + " : elle ne peut plus être modifiée ni supprimée."
            );
        }

        return saisie;
    }

    /** Une journée ne peut pas dépasser 24 heures, tous projets confondus. */
    private void verifierTotalJournee(
            Utilisateur employe,
            Valide valide,
            Integer idExclu) {

        BigDecimal dejaSaisi = saisieRepository.totaliserJournee(
            employe.getIdUtilisateur(),
            valide.dateTravail(),
            idExclu
        );

        if (dejaSaisi.add(valide.heures()).compareTo(MAXIMUM_JOUR) > 0) {
            throw refus(
                HttpStatus.CONFLICT,
                "Cette saisie porterait la journée du "
                    + valide.dateTravail().format(FORMAT_DATE)
                    + " au-delà de 24 heures (déjà saisi : "
                    + dejaSaisi.stripTrailingZeros().toPlainString() + " h)."
            );
        }
    }

    private void appliquer(SaisieTemps saisie, Valide valide) {
        saisie.setTache(valide.tache());
        saisie.setDateTravail(valide.dateTravail());
        saisie.setHeures(valide.heures());
        saisie.setNote(valide.note());
    }

    /** Une feuille brouillon restée sans saisie est retirée. */
    private void retirerSiVide(FeuilleTemps feuille) {
        if (FeuilleTemps.BROUILLON.equals(feuille.getStatutFeuille())
                && saisieRepository.countByFeuille_IdFeuille(
                    feuille.getIdFeuille()) == 0) {

            feuilleRepository.delete(feuille);
        }
    }

    // ------------------------------------------------------------------
    // Outils
    // ------------------------------------------------------------------

    private Utilisateur employeConnecte(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw refus(HttpStatus.UNAUTHORIZED, "Connexion requise.");
        }

        boolean autorise =
            authentication.getAuthorities().stream()
                .anyMatch(autorite ->
                    "ROLE_EMPLOYE".equals(autorite.getAuthority())
                );

        if (!autorise) {
            throw refus(
                HttpStatus.FORBIDDEN,
                "Accès réservé à l'espace employé."
            );
        }

        Utilisateur employe = utilisateurRepository
            .findByCourriel(authentication.getName())
            .orElseThrow(() -> refus(
                HttpStatus.UNAUTHORIZED,
                "Compte introuvable."
            ));

        if (!Boolean.TRUE.equals(employe.getEstActif())
                || employe.getRole() == null
                || !"EMPLOYE".equals(employe.getRole().getCodeRole())) {

            throw refus(
                HttpStatus.FORBIDDEN,
                "Le compte doit être un employé actif. Reconnectez-vous."
            );
        }

        return employe;
    }

    private SaisieTempsDto.Reponse reponse(SaisieTemps saisie) {
        Tache tache = saisie.getTache();
        Projet projet = tache.getProjet();
        FeuilleTemps feuille = saisie.getFeuille();

        return new SaisieTempsDto.Reponse(
            saisie.getIdSaisie(),
            tache.getIdTache(),
            tache.getNomTache(),
            projet.getIdProjet(),
            projet.getCodeProjet(),
            projet.getTitre(),
            saisie.getDateTravail(),
            saisie.getHeures(),
            saisie.getNote(),
            feuille.getIdFeuille(),
            feuille.getStatutFeuille(),
            feuille.estModifiable()
        );
    }

    private static String libelle(String statut) {
        return switch (statut) {
            case FeuilleTemps.SOUMISE -> "soumise";
            case FeuilleTemps.APPROUVEE -> "approuvée";
            case FeuilleTemps.REJETEE -> "rejetée";
            default -> "en brouillon";
        };
    }

    private static ResponseStatusException refus(
            HttpStatus statut,
            String message) {

        return new ResponseStatusException(statut, message);
    }
}
