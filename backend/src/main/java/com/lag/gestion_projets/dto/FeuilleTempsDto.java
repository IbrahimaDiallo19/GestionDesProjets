package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class FeuilleTempsDto {

    private FeuilleTempsDto() {
    }

    /** Une tâche de la feuille, avec ses heures du lundi au dimanche. */
    public record Ligne(
        Integer idTache,
        String nomTache,
        List<BigDecimal> jours,
        BigDecimal total
    ) {
    }

    /** Une feuille d'un projet pour la semaine affichée. */
    public record Feuille(
        Integer idFeuille,
        Integer idProjet,
        String codeProjet,
        String titreProjet,
        LocalDate semaineDebut,
        String statutFeuille,
        LocalDateTime dateSoumission,
        LocalDateTime dateDecision,
        String approbateur,
        String motifRejet,
        boolean soumettable,
        List<Ligne> lignes,
        List<BigDecimal> totauxJours,
        BigDecimal total
    ) {
    }

    /** La semaine complète : une feuille par projet et le total tous projets (US-15). */
    public record Semaine(
        LocalDate semaineDebut,
        LocalDate semaineFin,
        List<Feuille> feuilles,
        BigDecimal totalSemaine
    ) {
    }

    /** Une ligne de l'historique des feuilles. */
    public record Historique(
        Integer idFeuille,
        LocalDate semaineDebut,
        LocalDate semaineFin,
        Integer idProjet,
        String codeProjet,
        String titreProjet,
        BigDecimal total,
        String statutFeuille,
        LocalDateTime dateSoumission,
        LocalDateTime dateDecision,
        String motifRejet
    ) {
    }
}
