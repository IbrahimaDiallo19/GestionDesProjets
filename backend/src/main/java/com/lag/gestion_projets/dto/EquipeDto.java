package com.lag.gestion_projets.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public final class EquipeDto {

  private EquipeDto() {}

  public record Enregistrement(
    @NotBlank @Size(max = 100) String nom,
    @Positive Integer idEquipeParente
  ) {}

  public record AjoutMembre(@NotNull @Positive Integer idEmploye) {}

  public record Suppression(@NotBlank String confirmationNom) {}

  public record Membre(
    Integer idEmploye,
    String prenom,
    String nom,
    String courriel,
    boolean estActif,
    String codeRole
  ) {}

  public record Reponse(
    Integer idEquipe,
    String nom,
    Integer idEquipeParente,
    int niveau,
    List<Membre> membres
  ) {}

  public record Tableau(
    ProjetDto.Reponse projet,
    List<Reponse> equipes,
    long nombreMembresDistincts
  ) {}
}
