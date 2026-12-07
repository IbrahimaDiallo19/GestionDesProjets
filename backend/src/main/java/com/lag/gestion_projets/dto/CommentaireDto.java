package com.lag.gestion_projets.dto;

import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.List;

public final class CommentaireDto {

  private CommentaireDto() {}

  public record Creation(
    @NotBlank @Size(max = 4000) String contenu,
    @Positive Integer idParent
  ) {}

  public record Modification(@NotBlank @Size(max = 4000) String contenu) {}

  public record Message(
    Integer idCommentaire,
    Integer idParent,
    Integer idAuteur,
    String prenomAuteur,
    String nomAuteur,
    String contenu,
    OffsetDateTime datePublication,
    OffsetDateTime dateModification,
    OffsetDateTime limiteModification,
    boolean modifiable,
    boolean aRecuReponse
  ) {}

  public record Fil(
    Integer idTache,
    String nomTache,
    boolean peutCommenter,
    List<Message> commentaires
  ) {}
}
