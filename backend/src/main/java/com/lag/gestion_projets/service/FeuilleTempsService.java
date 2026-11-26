package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.FeuilleTempsDto;
import com.lag.gestion_projets.entity.FeuilleTemps;
import com.lag.gestion_projets.entity.SaisieTemps;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.FeuilleTempsRepository;
import com.lag.gestion_projets.repository.SaisieTempsRepository;
import com.lag.gestion_projets.repository.UtilisateurRepository;

/**
 * Feuilles hebdomadaires de l'employé : consultation, historique et
 * soumission (L1.3, US-15 et US-25).
 */
@Service
@Transactional(readOnly = true)
public class FeuilleTempsService {

    private static final ZoneId FUSEAU =
        ZoneId.of("America/Toronto");

    private final FeuilleTempsRepository feuilleRepository;
    private final SaisieTempsRepository saisieRepository;
    private final UtilisateurRepository utilisateurRepository;

    public FeuilleTempsService(
            FeuilleTempsRepository feuilleRepository,
            SaisieTempsRepository saisieRepository,
            UtilisateurRepository utilisateurRepository) {

        this.feuilleRepository = feuilleRepository;
        this.saisieRepository = saisieRepository;
        this.utilisateurRepository = utilisateurRepository;
    }

    // ------------------------------------------------------------------
    // Consultation
    // ------------------------------------------------------------------

    /**
     * Les feuilles de l'employé pour la semaine qui contient la date donnée
     * (semaine en cours par défaut), une par projet, avec le total de la
     * semaine tous projets confondus (US-15).
     */
    public FeuilleTempsDto.Semaine semaine(
            LocalDate date,
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);

        LocalDate lundi = (date == null ? LocalDate.now(FUSEAU) : date)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

        LocalDate dimanche = lundi.plusDays(6);

        List<FeuilleTemps> feuilles = feuilleRepository
            .trouverSemaineEmploye(employe.getIdUtilisateur(), lundi);

        // Saisies de la semaine, regroupées par feuille.
        Map<Integer, List<SaisieTemps>> parFeuille = saisieRepository
            .trouverPourEmploye(employe.getIdUtilisateur(), lundi, dimanche)
            .stream()
            .collect(Collectors.groupingBy(
                saisie -> saisie.getFeuille().getIdFeuille()
            ));

        List<FeuilleTempsDto.Feuille> resultat = feuilles.stream()
            .map(feuille -> feuille(
                feuille,
                parFeuille.getOrDefault(feuille.getIdFeuille(), List.of())
            ))
            .toList();

        BigDecimal totalSemaine = resultat.stream()
            .map(FeuilleTempsDto.Feuille::total)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new FeuilleTempsDto.Semaine(
            lundi,
            dimanche,
            resultat,
            totalSemaine
        );
    }

    /** Toutes les feuilles de l'employé, de la plus récente à la plus ancienne. */
    public List<FeuilleTempsDto.Historique> historique(
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);

        Map<Integer, BigDecimal> totaux = saisieRepository
            .totaliserParFeuille(employe.getIdUtilisateur())
            .stream()
            .collect(Collectors.toMap(
                SaisieTempsRepository.TotalParFeuille::getIdFeuille,
                SaisieTempsRepository.TotalParFeuille::getTotal
            ));

        return feuilleRepository
            .trouverHistoriqueEmploye(employe.getIdUtilisateur())
            .stream()
            .map(feuille -> new FeuilleTempsDto.Historique(
                feuille.getIdFeuille(),
                feuille.getSemaineDebut(),
                feuille.getSemaineFin(),
                feuille.getProjet().getIdProjet(),
                feuille.getProjet().getCodeProjet(),
                feuille.getProjet().getTitre(),
                totaux.getOrDefault(feuille.getIdFeuille(), BigDecimal.ZERO),
                feuille.getStatutFeuille(),
                feuille.getDateSoumission(),
                feuille.getDateDecision(),
                feuille.getMotifRejet()
            ))
            .toList();
    }

    // ------------------------------------------------------------------
    // Soumission
    // ------------------------------------------------------------------

    /**
     * Soumet une feuille au gestionnaire du projet (US-25).
     * Seule une feuille en brouillon ou rejetée, et non vide, peut l'être.
     * Ensuite, l'employé ne peut plus modifier ses saisies.
     */
    @Transactional
    public FeuilleTempsDto.Feuille soumettre(
            Integer idFeuille,
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);

        FeuilleTemps feuille = feuilleRepository.verrouiller(idFeuille)
            .filter(trouvee -> trouvee.getEmploye().getIdUtilisateur()
                .equals(employe.getIdUtilisateur()))
            .orElseThrow(() -> refus(
                HttpStatus.NOT_FOUND,
                "Feuille introuvable."
            ));

        if (!feuille.estModifiable()) {
            throw refus(
                HttpStatus.CONFLICT,
                FeuilleTemps.SOUMISE.equals(feuille.getStatutFeuille())
                    ? "Cette feuille est déjà soumise : elle attend la vérification du gestionnaire."
                    : "Cette feuille est approuvée : elle est verrouillée."
            );
        }

        List<SaisieTemps> saisies =
            saisieRepository.trouverParFeuille(feuille.getIdFeuille());

        if (saisies.isEmpty()) {
            throw refus(
                HttpStatus.CONFLICT,
                "La feuille est vide : saisissez au moins une heure avant de la soumettre."
            );
        }

        feuille.setStatutFeuille(FeuilleTemps.SOUMISE);
        feuille.setDateSoumission(LocalDateTime.now(FUSEAU));

        // Une nouvelle soumission efface la décision précédente (rejet).
        feuille.setApprobateur(null);
        feuille.setDateDecision(null);
        feuille.setMotifRejet(null);

        feuilleRepository.saveAndFlush(feuille);

        return feuille(feuille, saisies);
    }

    // ------------------------------------------------------------------
    // Construction de la grille
    // ------------------------------------------------------------------

    /** Grille d'une feuille : réutilisée par l'approbation du gestionnaire (L1.4). */
    public FeuilleTempsDto.Feuille feuille(
            FeuilleTemps feuille,
            List<SaisieTemps> saisies) {

        LocalDate lundi = feuille.getSemaineDebut();

        // Une ligne par tâche, dans l'ordre d'apparition.
        Map<Integer, BigDecimal[]> joursParTache = new LinkedHashMap<>();
        Map<Integer, String> noms = new LinkedHashMap<>();
        BigDecimal[] totauxJours = zeros();

        for (SaisieTemps saisie : saisies) {
            int jour = (int) ChronoUnit.DAYS.between(lundi, saisie.getDateTravail());

            if (jour < 0 || jour > 6) {
                continue;
            }

            Integer idTache = saisie.getTache().getIdTache();
            noms.putIfAbsent(idTache, saisie.getTache().getNomTache());

            BigDecimal[] jours = joursParTache.computeIfAbsent(
                idTache,
                id -> zeros()
            );

            jours[jour] = jours[jour].add(saisie.getHeures());
            totauxJours[jour] = totauxJours[jour].add(saisie.getHeures());
        }

        List<FeuilleTempsDto.Ligne> lignes = new ArrayList<>();

        for (var entree : joursParTache.entrySet()) {
            List<BigDecimal> jours = List.of(entree.getValue());

            lignes.add(new FeuilleTempsDto.Ligne(
                entree.getKey(),
                noms.get(entree.getKey()),
                jours,
                somme(jours)
            ));
        }

        List<BigDecimal> totaux = List.of(totauxJours);

        Utilisateur approbateur = feuille.getApprobateur();

        return new FeuilleTempsDto.Feuille(
            feuille.getIdFeuille(),
            feuille.getProjet().getIdProjet(),
            feuille.getProjet().getCodeProjet(),
            feuille.getProjet().getTitre(),
            lundi,
            feuille.getStatutFeuille(),
            feuille.getDateSoumission(),
            feuille.getDateDecision(),
            approbateur == null
                ? null
                : approbateur.getPrenom() + " " + approbateur.getNom(),
            feuille.getMotifRejet(),
            feuille.estModifiable() && !lignes.isEmpty(),
            Collections.unmodifiableList(lignes),
            totaux,
            somme(totaux)
        );
    }

    private static BigDecimal[] zeros() {
        BigDecimal[] tableau = new BigDecimal[7];
        java.util.Arrays.fill(tableau, BigDecimal.ZERO);
        return tableau;
    }

    private static BigDecimal somme(List<BigDecimal> valeurs) {
        return valeurs.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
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

    private static ResponseStatusException refus(
            HttpStatus statut,
            String message) {

        return new ResponseStatusException(statut, message);
    }
}
