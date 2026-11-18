package com.lag.gestion_projets.controller;

import com.lag.gestion_projets.dto.CreationUtilisateurRequest;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.service.UtilisateurService;

import jakarta.validation.Valid;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/utilisateurs")
public class UtilisateurController {

    private final UtilisateurService utilisateurService;

    public UtilisateurController(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @PostMapping
    public ResponseEntity<UtilisateurResponse> creerUtilisateur(
            @Valid @RequestBody CreationUtilisateurRequest demande) {

        Utilisateur utilisateur = utilisateurService.creerUtilisateur(
                demande.nom(),
                demande.prenom(),
                demande.courriel(),
                demande.motDePasse(),
                demande.codeRole(),
                demande.estActif()
        );

        UtilisateurResponse reponse = new UtilisateurResponse(
                utilisateur.getIdUtilisateur(),
                utilisateur.getNom(),
                utilisateur.getPrenom(),
                utilisateur.getCourriel(),
                utilisateur.getRole().getCodeRole(),
                utilisateur.getEstActif()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(reponse);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> gererDonneesInvalides(
            IllegalArgumentException exception) {

        return ResponseEntity.badRequest().body(
                Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> gererConflit() {

        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                Map.of("message",
                        "Enregistrement impossible : vérifie notamment "
                        + "si le courriel est déjà utilisé."));
    }

    public record UtilisateurResponse(
            Integer idUtilisateur,
            String nom,
            String prenom,
            String courriel,
            String codeRole,
            Boolean estActif
    ) {
    }
}