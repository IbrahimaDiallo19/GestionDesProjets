package com.lag.gestion_projets.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreationUtilisateurRequest(

        @NotBlank
        @Size(max = 50)
        String nom,

        @NotBlank
        @Size(max = 50)
        String prenom,

        @NotBlank
        @Email
        @Size(max = 100)
        String courriel,

        @NotBlank
        String motDePasse,

        @NotBlank
        @Size(max = 20)
        String codeRole,

        Boolean estActif
) {
}