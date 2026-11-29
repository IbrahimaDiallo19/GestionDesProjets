package com.lag.gestion_projets.controller;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.TacheDto;
import com.lag.gestion_projets.service.TacheService;

@RestController
@RequestMapping("/api/projets/{idProjet}/taches")
public class TacheController {

    private static final Logger log =
        LoggerFactory.getLogger(TacheController.class);

    private final TacheService tacheService;

    public TacheController(TacheService tacheService) {
        this.tacheService = tacheService;
    }

    @GetMapping
    public List<TacheDto.Reponse> lister(
            @PathVariable("idProjet") Integer idProjet,
            Authentication authentication) {

        return tacheService.lister(
            idProjet,
            authentication
        );
    }

    @GetMapping("/{idTache}")
    public TacheDto.Reponse consulter(
            @PathVariable("idProjet") Integer idProjet,
            @PathVariable("idTache") Integer idTache,
            Authentication authentication) {

        return tacheService.consulter(
            idProjet,
            idTache,
            authentication
        );
    }

    @PostMapping
    public ResponseEntity<TacheDto.Reponse> creer(
            @PathVariable("idProjet") Integer idProjet,
            @RequestBody TacheDto.Creation donnees,
            Authentication authentication) {

        TacheDto.Reponse resultat = tacheService.creer(
            idProjet,
            donnees,
            authentication
        );

        URI adresse = URI.create(
            "/api/projets/" + idProjet +
            "/taches/" + resultat.idTache()
        );

        return ResponseEntity.created(adresse).body(resultat);
    }

    @PutMapping("/{idTache}")
    public TacheDto.Reponse modifier(
           @PathVariable("idProjet") Integer idProjet,
           @PathVariable("idTache") Integer idTache,
           @RequestBody TacheDto.Modification donnees,
           Authentication authentication) {

        return tacheService.modifier(
            idProjet,
            idTache,
            donnees,
            authentication
        );
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> erreurMetier(
            ResponseStatusException exception) {

        String message = exception.getReason() == null
            ? "Opération refusée."
            : exception.getReason();

        return ResponseEntity
            .status(exception.getStatusCode())
            .body(Map.of("message", message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> donneesInvalides(
            HttpMessageNotReadableException exception) {

        return ResponseEntity
            .badRequest()
            .body(Map.of(
                "message",
                "Données invalides. Vérifie les nombres, les identifiants et la date au format AAAA-MM-JJ."
            ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> conflit(
            DataIntegrityViolationException exception) {

        log.warn(
            "Conflit d'intégrité lors de la création d'une tâche.",
            exception
        );

        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(Map.of(
                "message",
                "La tâche n'a pas pu être enregistrée : les données du projet ou de sa hiérarchie ont changé."
            ));
    }
}