package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class TacheDto {

    private TacheDto() {
    }

    public record Creation(
        String nomTache,
        String description,
        String statutTache,
        BigDecimal heuresEstimees,
        LocalDate dateEcheance,
        Integer idTacheParente
    ) {
    }

    public record Modification(
        String nomTache,
        String description,
        String statutTache,
        BigDecimal heuresEstimees,
        LocalDate dateEcheance,
        boolean confirmerFermeture
    ) {
    }

    public record Reponse(
        Integer idTache,
        Integer idProjet,
        Integer idTacheParente,
        String nomTache,
        String description,
        String statutTache,
        BigDecimal heuresEstimees,
        LocalDate dateEcheance,
        boolean tacheFinale,
        boolean modifiable
    ) {
    }
}