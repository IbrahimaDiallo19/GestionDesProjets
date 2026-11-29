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

import com.lag.gestion_projets.dto.ProjetDto;
import com.lag.gestion_projets.service.ProjetService;

@RestController
@RequestMapping("/api/projets")
public class ProjetController {

    private static final Logger log =
        LoggerFactory.getLogger(ProjetController.class);

    private final ProjetService projetService;

    public ProjetController(ProjetService projetService) {
        this.projetService = projetService;
    }

    @GetMapping
    public List<ProjetDto.Reponse> lister(
            @RequestParam(defaultValue = "false") boolean mesProjets,
            Authentication authentication) {

        return projetService.lister(
            authentication,
            mesProjets
        );
    }

    @GetMapping("/{idProjet}")
    public ProjetDto.Reponse consulter(
            @PathVariable Integer idProjet,
            Authentication authentication) {

        return projetService.consulter(
            idProjet,
            authentication
        );
    }

    @PostMapping
    public ResponseEntity<ProjetDto.Reponse> creer(
            @RequestBody ProjetDto.Enregistrement donnees,
            Authentication authentication) {

        ProjetDto.Reponse resultat =
            projetService.creer(donnees, authentication);

        return ResponseEntity
            .created(URI.create(
                "/api/projets/" + resultat.idProjet()
            ))
            .body(resultat);
    }

    @PutMapping("/{idProjet}")
    public ProjetDto.Reponse modifier(
            @PathVariable Integer idProjet,
            @RequestBody ProjetDto.Enregistrement donnees,
            Authentication authentication) {

        return projetService.modifier(
            idProjet,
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

        return ResponseEntity
            .badRequest()
            .body(Map.of(
                "message",
                "Données invalides. Vérifie les nombres et les dates au format AAAA-MM-JJ."
            ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> conflitEnregistrement(
            DataIntegrityViolationException exception) {

        log.warn(
            "Conflit d'intégrité lors de l'enregistrement d'un projet.",
            exception
        );

        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(Map.of(
                "message",
                "Enregistrement refusé : conflit avec les données existantes. Le code du projet peut déjà être utilisé."
            ));
    }
}