package com.lag.gestion_projets.controller;

import java.util.Map;
import jakarta.validation.Valid;
import com.lag.gestion_projets.dto.SuppressionProjetDto;
import com.lag.gestion_projets.service.SuppressionProjetService;
import org.springframework.dao.DataAccessException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/projets")
public class SuppressionProjetController {
    private final SuppressionProjetService service;
    public SuppressionProjetController(SuppressionProjetService service){this.service=service;}
    @GetMapping("/{id}/suppression") public SuppressionProjetDto.Apercu preparer(@PathVariable Integer id,Authentication auth){return service.preparer(id,auth);}
    @DeleteMapping("/{id}") public ResponseEntity<Void> supprimer(@PathVariable Integer id,@Valid @RequestBody SuppressionProjetDto.Demande demande,Authentication auth){service.supprimer(id,demande,auth);return ResponseEntity.noContent().build();}
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> metier(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("message",e.getReason()==null?"Opération refusée.":e.getReason()));}
    @ExceptionHandler({MethodArgumentNotValidException.class,HttpMessageNotReadableException.class}) public ResponseEntity<Map<String,String>> invalide(Exception e){return ResponseEntity.badRequest().body(Map.of("message","Le code de confirmation et l'aperçu de suppression sont obligatoires."));}
    @ExceptionHandler(DataAccessException.class) public ResponseEntity<Map<String,String>> conflit(DataAccessException e){return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message","La suppression a été annulée : des données liées ou une autre opération empêchent sa réalisation. Actualisez avant de réessayer."));}
}
