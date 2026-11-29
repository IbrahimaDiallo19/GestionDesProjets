package com.lag.gestion_projets.dto;

import java.util.List;

public final class AffectationTacheDto {

    private AffectationTacheDto() {
    }

    public record Employe(
        Integer idUtilisateur,
        String prenom,
        String nom,
        String courriel,
        boolean estActif
    ) {
    }

    public record Enregistrement(
        List<Integer> idEmployes
    ) {
    }
}