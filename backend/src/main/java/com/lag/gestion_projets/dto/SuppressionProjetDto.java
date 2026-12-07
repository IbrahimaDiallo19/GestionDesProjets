package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import jakarta.validation.constraints.*;

public final class SuppressionProjetDto {
    private SuppressionProjetDto() {}
    public record Demande(@NotBlank String confirmationCode,
        @NotBlank @Pattern(regexp="[0-9a-f]{64}") String empreinte) {}
    public record Apercu(Integer idProjet,String codeProjet,String titre,String statutProjet,
        long nombreTaches,long nombreAffectations,long nombreFeuilles,long nombreSaisies,
        BigDecimal heuresNonApprouvees,long nombreEquipes,long nombreAppartenances,long nombreCommentaires,boolean possible,String motifRefus,String empreinte) {}
}
