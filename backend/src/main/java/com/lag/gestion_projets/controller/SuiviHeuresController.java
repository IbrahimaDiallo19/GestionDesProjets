package com.lag.gestion_projets.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.SuiviDto;
import com.lag.gestion_projets.service.SuiviHeuresService;

/** Heures estimées, réelles, approuvées et écart (L1.5). */
@RestController
@RequestMapping("/api/suivi")
public class SuiviHeuresController {

    private final SuiviHeuresService service;

    public SuiviHeuresController(SuiviHeuresService service) {
        this.service = service;
    }

    /** Tous les projets, ou seulement ceux du gestionnaire connecté (?mesProjets=true). */
    @GetMapping("/projets")
    public ResponseEntity<List<SuiviDto.Projet>> projets(
            @RequestParam(name = "mesProjets", defaultValue = "false") boolean mesProjets,
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.projets(authentication, mesProjets));
    }

    @GetMapping("/projets/{idProjet}")
    public ResponseEntity<SuiviDto.ProjetDetail> projet(
            @PathVariable("idProjet") Integer idProjet,
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.projet(idProjet, authentication));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> erreurMetier(
            ResponseStatusException exception) {

        return ResponseEntity
            .status(exception.getStatusCode())
            .cacheControl(CacheControl.noStore())
            .body(Map.of(
                "message",
                exception.getReason() == null ? "Opération refusée." : exception.getReason()
            ));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> parametreInvalide(
            MethodArgumentTypeMismatchException exception) {

        return ResponseEntity.badRequest().body(Map.of("message", "Identifiant invalide."));
    }
}
