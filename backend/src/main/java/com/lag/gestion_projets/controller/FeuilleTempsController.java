package com.lag.gestion_projets.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.FeuilleTempsDto;
import com.lag.gestion_projets.service.FeuilleTempsService;

/** Feuilles de temps de l'employé connecté (L1.3). */
@RestController
@RequestMapping("/api/feuilles")
public class FeuilleTempsController {

    private final FeuilleTempsService service;

    public FeuilleTempsController(FeuilleTempsService service) {
        this.service = service;
    }

    /** Semaine qui contient la date donnée (AAAA-MM-JJ), ou semaine en cours. */
    @GetMapping("/semaine")
    public ResponseEntity<FeuilleTempsDto.Semaine> semaine(
            @RequestParam(name = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date,
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.semaine(date, authentication));
    }

    @GetMapping("/historique")
    public ResponseEntity<List<FeuilleTempsDto.Historique>> historique(
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.historique(authentication));
    }

    @PostMapping("/{idFeuille}/soumettre")
    public FeuilleTempsDto.Feuille soumettre(
            @PathVariable("idFeuille") Integer idFeuille,
            Authentication authentication) {

        return service.soumettre(idFeuille, authentication);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> erreurMetier(
            ResponseStatusException exception) {

        return ResponseEntity
            .status(exception.getStatusCode())
            .cacheControl(CacheControl.noStore())
            .body(Map.of(
                "message",
                exception.getReason() == null
                    ? "Opération refusée."
                    : exception.getReason()
            ));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<Map<String, String>> parametreInvalide(
            MethodArgumentTypeMismatchException exception) {

        return ResponseEntity.badRequest().body(Map.of(
            "message",
            "Date ou identifiant invalide."
        ));
    }
}
