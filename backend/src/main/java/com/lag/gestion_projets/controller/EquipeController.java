package com.lag.gestion_projets.controller;

import com.lag.gestion_projets.dto.EquipeDto;
import com.lag.gestion_projets.service.EquipeService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/projets/{idProjet}/equipes")
public class EquipeController {

  private final EquipeService service;

  public EquipeController(EquipeService service) {
    this.service = service;
  }

  @GetMapping
  public EquipeDto.Tableau lister(
    @PathVariable Integer idProjet,
    Authentication auth
  ) {
    return service.lister(idProjet, auth);
  }

  @GetMapping("/{idEquipe}")
  public EquipeDto.Reponse consulter(
    @PathVariable Integer idProjet,
    @PathVariable Integer idEquipe,
    Authentication auth
  ) {
    return service.consulter(idProjet, idEquipe, auth);
  }

  @PostMapping
  public ResponseEntity<EquipeDto.Reponse> creer(
    @PathVariable Integer idProjet,
    @Valid @RequestBody EquipeDto.Enregistrement demande,
    Authentication auth
  ) {
    var e = service.creer(idProjet, demande, auth);
    return ResponseEntity.created(
      URI.create("/api/projets/" + idProjet + "/equipes/" + e.idEquipe())
    ).body(e);
  }

  @PutMapping("/{idEquipe}")
  public EquipeDto.Reponse modifier(
    @PathVariable Integer idProjet,
    @PathVariable Integer idEquipe,
    @Valid @RequestBody EquipeDto.Enregistrement demande,
    Authentication auth
  ) {
    return service.modifier(idProjet, idEquipe, demande, auth);
  }

  @PostMapping("/{idEquipe}/membres")
  public EquipeDto.Reponse ajouter(
    @PathVariable Integer idProjet,
    @PathVariable Integer idEquipe,
    @Valid @RequestBody EquipeDto.AjoutMembre demande,
    Authentication auth
  ) {
    return service.ajouter(idProjet, idEquipe, demande.idEmploye(), auth);
  }

  @DeleteMapping("/{idEquipe}/membres/{idEmploye}")
  public ResponseEntity<Void> retirer(
    @PathVariable Integer idProjet,
    @PathVariable Integer idEquipe,
    @PathVariable Integer idEmploye,
    Authentication auth
  ) {
    service.retirer(idProjet, idEquipe, idEmploye, auth);
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping("/{idEquipe}")
  public ResponseEntity<Void> supprimer(
    @PathVariable Integer idProjet,
    @PathVariable Integer idEquipe,
    @Valid @RequestBody EquipeDto.Suppression demande,
    Authentication auth
  ) {
    service.supprimer(idProjet, idEquipe, demande, auth);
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
        "Vérifiez le nom de l'équipe et les identifiants sélectionnés."
      )
    );
  }

  @ExceptionHandler(DataAccessException.class)
  public ResponseEntity<Map<String, String>> conflit(DataAccessException e) {
    return ResponseEntity.status(HttpStatus.CONFLICT).body(
      Map.of(
        "message",
        "Opération annulée : les données ont changé ou possèdent des liens qui empêchent la modification. Actualisez avant de réessayer."
      )
    );
  }
}
