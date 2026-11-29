package com.lag.gestion_projets.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.MesTachesDto;
import com.lag.gestion_projets.service.MesTachesService;

@RestController
@RequestMapping("/api/mes-taches")
public class MesTachesController {

    private final MesTachesService service;

    public MesTachesController(
            MesTachesService service) {

        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<MesTachesDto.Reponse>> lister(
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.lister(authentication));
    }

    @GetMapping("/{idTache}")
    public ResponseEntity<MesTachesDto.Reponse> consulter(
            @PathVariable("idTache") Integer idTache,
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.consulter(
                idTache,
                authentication
            ));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> erreur(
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
}