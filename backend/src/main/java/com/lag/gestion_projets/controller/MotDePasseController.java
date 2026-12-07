package com.lag.gestion_projets.controller;

import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.lag.gestion_projets.service.MotDePasseService;

@RestController
@RequestMapping("/api/mot-de-passe")
public class MotDePasseController {
    private final MotDePasseService service;
    public MotDePasseController(MotDePasseService service) { this.service=service; }
    @PostMapping
    public Map<String,String> changer(@RequestBody Demande demande,HttpServletRequest request) {
        var session=request.getSession(false);
        if (session==null || !(session.getAttribute("LAG_ID_UTILISATEUR") instanceof Integer id)
                || !(session.getAttribute("LAG_VERSION_ACCES") instanceof Long version))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Reconnectez-vous.");
        var resultat=service.changer(id,version,demande.nouveauMotDePasse(),demande.confirmation());
        // Le service a terminé sa transaction avant de rendre la session utilisable.
        session.setAttribute("LAG_VERSION_ACCES",resultat.version());
        return Map.of("destination",resultat.destination());
    }
    public record Demande(String nouveauMotDePasse,String confirmation) {}
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String,String>> erreur(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("message",e.getReason()==null?"Opération refusée.":e.getReason()));
    }
}
