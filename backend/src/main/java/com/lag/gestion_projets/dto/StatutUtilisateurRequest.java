package com.lag.gestion_projets.dto;

import jakarta.validation.constraints.NotNull;

public record StatutUtilisateurRequest(
    @NotNull Boolean estActif,
    @NotNull Boolean statutActuel
) {}
