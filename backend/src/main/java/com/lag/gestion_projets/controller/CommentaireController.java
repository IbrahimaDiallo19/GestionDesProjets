package com.lag.gestion_projets.controller;

import com.lag.gestion_projets.dto.CommentaireDto;
import com.lag.gestion_projets.service.CommentaireService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/commentaires/taches/{idTache}")
public class CommentaireController {

  private final CommentaireService service;

  public CommentaireController(CommentaireService service) {
    this.service = service;
  }

  @GetMapping
  public CommentaireDto.Fil lister(
    @PathVariable Integer idTache,
    Authentication auth
  ) {
    return service.lister(idTache, auth);
  }

  @PostMapping
  public ResponseEntity<CommentaireDto.Message> creer(
    @PathVariable Integer idTache,
    @Valid @RequestBody CommentaireDto.Creation d,
    Authentication auth
  ) {
    var c = service.creer(idTache, d, auth);
    return ResponseEntity.status(HttpStatus.CREATED).body(c);
  }

  @PutMapping("/{idCommentaire}")
  public CommentaireDto.Message modifier(
    @PathVariable Integer idTache,
    @PathVariable Integer idCommentaire,
    @Valid @RequestBody CommentaireDto.Modification d,
    Authentication auth
  ) {
    return service.modifier(idTache, idCommentaire, d, auth);
  }

  @DeleteMapping("/{idCommentaire}")
  public ResponseEntity<Void> supprimer(
    @PathVariable Integer idTache,
    @PathVariable Integer idCommentaire,
    Authentication auth
  ) {
    service.supprimer(idTache, idCommentaire, auth);
    return ResponseEntity.noContent().build();
  }

  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<Map<String, String>> metier(ResponseStatusException e) {
    return ResponseEntity.status(e.getStatusCode()).body(
      Map.of(
        "message",
        e.getReason() == null ? "Opération refusée." : e.getReason()
      )
    );
  }

  @ExceptionHandler(
    {
      MethodArgumentNotValidException.class,
      HttpMessageNotReadableException.class,
    }
  )
  public ResponseEntity<Map<String, String>> invalide(Exception e) {
    return ResponseEntity.badRequest().body(
      Map.of(
        "message",
        "Vérifiez le commentaire (1 à 4 000 caractères) et la réponse sélectionnée."
      )
    );
  }

  @ExceptionHandler(DataAccessException.class)
  public ResponseEntity<Map<String, String>> conflit(DataAccessException e) {
    return ResponseEntity.status(HttpStatus.CONFLICT).body(
      Map.of(
        "message",
        "La discussion a changé. Actualisez avant de réessayer."
      )
    );
  }
}
