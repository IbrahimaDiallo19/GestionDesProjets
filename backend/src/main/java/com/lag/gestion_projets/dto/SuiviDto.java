package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import java.util.List;

public final class SuiviDto {

    private SuiviDto() {
    }

    /**
     * Heures d'un projet. Les heures estimées sont la somme des tâches
     * finales ; le budget est la valeur saisie sur le projet.
     * Écart = heures réelles − heures estimées (positif = dépassement).
     */
    public record Projet(
        Integer idProjet,
        String codeProjet,
        String titre,
        String statutProjet,
        BigDecimal budget,
        BigDecimal estimees,
        BigDecimal reelles,
        BigDecimal approuvees,
        BigDecimal ecart,
        BigDecimal ecartBudget
    ) {
    }

    /** Heures d'une tâche, cumul de sa branche compris. */
    public record Tache(
        Integer idTache,
        Integer idTacheParente,
        BigDecimal estimees,
        BigDecimal reelles,
        BigDecimal approuvees,
        BigDecimal ecart,
        boolean finale
    ) {
    }

    public record ProjetDetail(
        Projet projet,
        List<Tache> taches
    ) {
    }
}
