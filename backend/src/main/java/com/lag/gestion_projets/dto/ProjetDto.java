package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class ProjetDto {

    private ProjetDto() {
    }

    public record Enregistrement(
        String codeProjet,
        String titre,
        String description,
        BigDecimal heuresEstimeesTotales,
        LocalDate dateDebut,
        LocalDate dateEcheance,
        String statutProjet,
        Integer idGestionnaire
    ) {
    }

    public record Reponse(
        Integer idProjet,
        String codeProjet,
        String titre,
        String description,
        BigDecimal heuresEstimeesTotales,
        LocalDate dateDebut,
        LocalDate dateEcheance,
        String statutProjet,
        Integer idGestionnaire,
        String prenomGestionnaire,
        String nomGestionnaire,
        boolean modifiable
    ) {
    }
}