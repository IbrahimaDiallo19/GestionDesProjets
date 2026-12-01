package com.lag.gestion_projets.controller;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.SaisieTempsDto;
import com.lag.gestion_projets.service.SaisieTempsService;

/** API de saisie des heures de l'employé connecté (L1.2). */
@RestController
@RequestMapping("/api/saisies")
public class SaisieTempsController {

    private static final Logger log =
        LoggerFactory.getLogger(SaisieTempsController.class);

    private final SaisieTempsService service;

    public SaisieTempsController(SaisieTempsService service) {
        this.service = service;
    }

    @GetMapping("/taches")
    public ResponseEntity<List<SaisieTempsDto.TacheSaisissable>> taches(
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.tachesSaisissables(authentication));
    }

    @GetMapping("/par-tache")
    public ResponseEntity<List<SaisieTempsDto.MesHeures>> parTache(
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.mesHeures(authentication));
    }

    @GetMapping
    public ResponseEntity<List<SaisieTempsDto.Reponse>> lister(
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.lister(authentication));
    }

    @PostMapping
    public ResponseEntity<SaisieTempsDto.Reponse> creer(
            @RequestBody SaisieTempsDto.Enregistrement donnees,
            Authentication authentication) {

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(service.creer(donnees, authentication));
    }

    @PutMapping("/{idSaisie}")
    public SaisieTempsDto.Reponse modifier(
            @PathVariable("idSaisie") Integer idSaisie,
            @RequestBody SaisieTempsDto.Enregistrement donnees,
            Authentication authentication) {

        return service.modifier(idSaisie, donnees, authentication);
    }

    @DeleteMapping("/{idSaisie}")
    public ResponseEntity<Void> supprimer(
            @PathVariable("idSaisie") Integer idSaisie,
            Authentication authentication) {

        service.supprimer(idSaisie, authentication);
        return ResponseEntity.noContent().build();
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

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> requeteInvalide(
            HttpMessageNotReadableException exception) {

        return ResponseEntity.badRequest().body(Map.of(
            "message",
            "Données invalides : vérifiez la tâche, la date et la durée."
        ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> conflit(
            DataIntegrityViolationException exception) {

        log.warn("Conflit lors de l'enregistrement d'une saisie.", exception);

        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(Map.of(
                "message",
                "Enregistrement impossible : les données ont changé. "
                    + "Actualisez la page et réessayez."
            ));
    }
}
