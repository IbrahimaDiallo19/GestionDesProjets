package com.lag.gestion_projets.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Aucun mot de passe ni statut : ces champs ne sont pas modifiés par L2.1.
public record ModificationUtilisateurRequest(
    @NotBlank @Size(max = 50) String nom,
    @NotBlank @Size(max = 50) String prenom,
    @NotBlank @Email @Size(max = 100) String courriel,
    @NotBlank @Pattern(regexp = "ADMIN|GESTIONNAIRE|EMPLOYE") String codeRole
) {}
