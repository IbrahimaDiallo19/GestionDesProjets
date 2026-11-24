package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class MesTachesDto {

    private MesTachesDto() {
    }

    public record Reponse(
        Integer idTache,
        Integer idProjet,
        String codeProjet,
        String titreProjet,
        String nomTache,
        String description,
        String statutTache,
        BigDecimal heuresEstimees,
        LocalDate dateEcheance,
        boolean tacheFinale,
        boolean enRetard
    ) {
    }
}