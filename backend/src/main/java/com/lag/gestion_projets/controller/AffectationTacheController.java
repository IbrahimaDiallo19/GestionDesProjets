package com.lag.gestion_projets.controller;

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

import com.lag.gestion_projets.dto.AffectationTacheDto;
import com.lag.gestion_projets.service.AffectationTacheService;

@RestController
@RequestMapping("/api/projets/{idProjet}")
public class AffectationTacheController {

    private static final Logger log =
        LoggerFactory.getLogger(AffectationTacheController.class);

    private final AffectationTacheService affectationService;

    public AffectationTacheController(
            AffectationTacheService affectationService) {

        this.affectationService = affectationService;
    }

    @GetMapping("/employes-disponibles")
    public List<AffectationTacheDto.Employe> employesDisponibles(
            @PathVariable("idProjet") Integer idProjet,
            Authentication authentication) {

        return affectationService.employesDisponibles(
            idProjet,
            authentication
        );
    }

    @GetMapping("/taches/{idTache}/affectations")
    public List<AffectationTacheDto.Employe> lister(
            @PathVariable("idProjet") Integer idProjet,
            @PathVariable("idTache") Integer idTache,
            Authentication authentication) {

        return affectationService.lister(
            idProjet,
            idTache,
            authentication
        );
    }

    @PutMapping("/taches/{idTache}/affectations")
    public List<AffectationTacheDto.Employe> enregistrer(
            @PathVariable("idProjet") Integer idProjet,
            @PathVariable("idTache") Integer idTache,
            @RequestBody AffectationTacheDto.Enregistrement donnees,
            Authentication authentication) {

        return affectationService.enregistrer(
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
    public ResponseEntity<Map<String, String>> requeteInvalide(
            HttpMessageNotReadableException exception) {

        return ResponseEntity.badRequest().body(Map.of(
            "message",
            "Sélection invalide. Les identifiants des employés "
                + "doivent être des nombres entiers."
        ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> conflit(
            DataIntegrityViolationException exception) {

        log.warn(
            "Conflit lors de l'enregistrement des affectations.",
            exception
        );

        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(Map.of(
                "message",
                "Enregistrement impossible : les données ont changé. "
                    + "Actualise la page et vérifie la sélection."
            ));
    }
}