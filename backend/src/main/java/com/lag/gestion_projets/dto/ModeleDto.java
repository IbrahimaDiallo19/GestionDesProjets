package com.lag.gestion_projets.dto;

import java.util.List;
import jakarta.validation.constraints.*;

public final class ModeleDto {
    private ModeleDto() {}
    public record Creation(@NotNull Integer idProjet, @NotBlank @Size(max=100) String nom) {}
    public record Suppression(@NotBlank @Size(max=100) String confirmationNom) {}
    public record Resume(Integer idModele, String codeModele, String nom, Integer idCreateur,
        String prenomCreateur, String nomCreateur, long nombreTaches, boolean supprimable) {}
    public record Tache(Integer idTache, Integer idTacheParente, String nomTache, int niveau) {}
    public record Detail(Resume modele, List<Tache> taches) {}
}
