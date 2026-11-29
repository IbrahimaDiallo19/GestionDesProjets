package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class KanbanDto {

    private KanbanDto() {
    }

    public record Employe(
        Integer idUtilisateur,
        String prenom,
        String nom,
        boolean estActif
    ) {
    }

    public record Carte(
        Integer idTache,
        Integer idTacheParente,
        String nomTache,
        String description,
        String statutTache,
        BigDecimal heuresEstimees,
        LocalDate dateEcheance,
        boolean tacheFinale,
        boolean modifiable,
        boolean enRetard,
        int finales,
        int finalesTerminees,
        BigDecimal progression,
        List<Employe> employes
    ) {
    }

    public record Tableau(
        ProjetDto.Reponse projet,
        List<Carte> taches,
        int finales,
        int finalesTerminees,
        BigDecimal progression,
        BigDecimal heuresEstimees
    ) {
    }

    public record ChangementStatut(
        String statutTache,
        String statutAttendu,
        boolean confirmerFermeture
    ) {
    }
}