package com.lag.gestion_projets.controller;

import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.KanbanDto;
import com.lag.gestion_projets.service.KanbanService;

@RestController
@RequestMapping("/api/projets/{idProjet}/kanban")
public class KanbanController {

    private final KanbanService service;

    public KanbanController(KanbanService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<KanbanDto.Tableau> consulter(
            @PathVariable("idProjet") Integer idProjet,
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.consulter(
                idProjet,
                authentication
            ));
    }

    @PatchMapping("/taches/{idTache}/statut")
    public ResponseEntity<KanbanDto.Tableau> changerStatut(
            @PathVariable("idProjet") Integer idProjet,
            @PathVariable("idTache") Integer idTache,
            @RequestBody KanbanDto.ChangementStatut donnees,
            Authentication authentication) {

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(service.changerStatut(
                idProjet,
                idTache,
                donnees,
                authentication
            ));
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

        return ResponseEntity.badRequest()
            .cacheControl(CacheControl.noStore())
            .body(Map.of(
                "message",
                "Demande de changement de statut invalide."
            ));
    }
}