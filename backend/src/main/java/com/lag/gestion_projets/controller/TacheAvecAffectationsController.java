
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
import com.lag.gestion_projets.service.TacheAvecAffectationsService;

@RestController
@RequestMapping("/api/projets/{idProjet}/taches")
public class TacheAvecAffectationsController {

    private static final Logger log =
        LoggerFactory.getLogger(TacheAvecAffectationsController.class);

    private final TacheAvecAffectationsService service;

    public TacheAvecAffectationsController(
            TacheAvecAffectationsService service) {
        this.service = service;
    }

    public record Creation(
        TacheDto.Creation tache,
        List<Integer> idEmployes
    ) {
    }

    public record Modification(
        TacheDto.Modification tache,
        List<Integer> idEmployes
    ) {
    }

    @PostMapping("/avec-affectations")
    public ResponseEntity<TacheDto.Reponse> creer(
            @PathVariable("idProjet") Integer idProjet,
            @RequestBody Creation donnees,
            Authentication authentication) {

        TacheDto.Reponse resultat = service.creer(
            idProjet,
            donnees.tache(),
            donnees.idEmployes(),
            authentication
        );

        return ResponseEntity.created(URI.create(
            "/api/projets/" + idProjet + "/taches/" + resultat.idTache()
        )).body(resultat);
    }

    @PutMapping("/{idTache}/avec-affectations")
    public TacheDto.Reponse modifier(
            @PathVariable("idProjet") Integer idProjet,
            @PathVariable("idTache") Integer idTache,
            @RequestBody Modification donnees,
            Authentication authentication) {

        return service.modifier(
            idProjet,
            idTache,
            donnees.tache(),
            donnees.idEmployes(),
            authentication
        );
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> erreurMetier(
            ResponseStatusException exception) {

        return ResponseEntity.status(exception.getStatusCode()).body(
            Map.of("message", exception.getReason() == null
                ? "Opération refusée."
                : exception.getReason())
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> requeteInvalide(
            HttpMessageNotReadableException exception) {

        return ResponseEntity.badRequest().body(Map.of(
            "message", "Données invalides. Vérifie les champs, les dates "
                + "et la sélection des employés."
        ));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> conflit(
            DataIntegrityViolationException exception) {

        log.warn("Conflit lors de l'enregistrement de la tâche.", exception);

        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
            "message", "Enregistrement refusé : les données ont changé. "
                + "Actualise la liste avant de réessayer."
        ));
    }
}





