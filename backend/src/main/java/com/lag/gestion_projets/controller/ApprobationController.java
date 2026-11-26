package com.lag.gestion_projets.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.ApprobationDto;
import com.lag.gestion_projets.service.ApprobationService;

/** Approbation des feuilles de temps par le gestionnaire (L1.4). */
@RestController
@RequestMapping("/api/approbations")
public class ApprobationController {

    private final ApprobationService service;

    public ApprobationController(ApprobationService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<ApprobationDto.Resume>> lister(
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.lister(authentication));
    }

    @GetMapping("/compteur")
    public ResponseEntity<ApprobationDto.Compteur> compteur(
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.compter(authentication));
    }

    @GetMapping("/{idFeuille}")
    public ResponseEntity<ApprobationDto.Detail> consulter(
            @PathVariable("idFeuille") Integer idFeuille,
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.consulter(idFeuille, authentication));
    }

    @PostMapping("/{idFeuille}/approuver")
    public ApprobationDto.Detail approuver(
            @PathVariable("idFeuille") Integer idFeuille,
            Authentication authentication) {

        return service.approuver(idFeuille, authentication);
    }

    @PostMapping("/{idFeuille}/rejeter")
    public ApprobationDto.Detail rejeter(
            @PathVariable("idFeuille") Integer idFeuille,
            @RequestBody ApprobationDto.Rejet donnees,
            Authentication authentication) {

        return service.rejeter(idFeuille, donnees, authentication);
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

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<Map<String, String>> requeteInvalide(
            RuntimeException exception) {

        return ResponseEntity.badRequest().body(Map.of(
            "message",
            "Requête invalide."
        ));
    }
}
