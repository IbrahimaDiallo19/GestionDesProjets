package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ApprobationDto {

    private ApprobationDto() {
    }

    /** Une feuille dans la liste du gestionnaire. */
    public record Resume(
        Integer idFeuille,
        Integer idEmploye,
        String employe,
        Integer idProjet,
        String codeProjet,
        String titreProjet,
        LocalDate semaineDebut,
        LocalDate semaineFin,
        String statutFeuille,
        BigDecimal total,
        LocalDateTime dateSoumission,
        LocalDateTime dateDecision
    ) {
    }

    /** Une saisie détaillée, avec sa note, pour la vérification. */
    public record Saisie(
        LocalDate dateTravail,
        String nomTache,
        BigDecimal heures,
        String note
    ) {
    }

    /** La feuille complète affichée au gestionnaire. */
    public record Detail(
        Integer idEmploye,
        String employe,
        String courriel,
        FeuilleTempsDto.Feuille feuille,
        List<Saisie> saisies,
        boolean decisionPossible
    ) {
    }

    /** Motif saisi par le gestionnaire pour un rejet (US-16). */
    public record Rejet(String motif) {
    }

    public record Compteur(long soumises) {
    }
}
