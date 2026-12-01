package com.lag.gestion_projets.controller;

import com.lag.gestion_projets.dto.CreationUtilisateurRequest;
import com.lag.gestion_projets.dto.ModificationUtilisateurRequest;
import com.lag.gestion_projets.dto.StatutUtilisateurRequest;
import com.lag.gestion_projets.dto.SuppressionUtilisateurRequest;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.MethodArgumentNotValidException;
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

    private final com.lag.gestion_projets.service.AccesProvisoireService acces;

    public UtilisateurController(UtilisateurService utilisateurService, com.lag.gestion_projets.service.AccesProvisoireService acces) {
        this.acces = acces;
        this.utilisateurService = utilisateurService;
    }

    @PostMapping
    public ResponseEntity<com.lag.gestion_projets.service.AccesProvisoireService.Resultat> creerUtilisateur(
            @Valid @RequestBody CreationUtilisateurRequest demande) {
        return ResponseEntity.status(HttpStatus.CREATED).body(acces.creer(demande));
    }

    @PostMapping("/{id}/acces-provisoires")
    public com.lag.gestion_projets.service.AccesProvisoireService.Resultat renouveler(@PathVariable Integer id, @Valid @RequestBody ReinitialisationAcces demande) {
        return acces.renouveler(id, demande.confirmationCourriel());
    }

    public record ReinitialisationAcces(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email String confirmationCourriel) {}

    @PutMapping("/{id}")
    public ModificationResponse modifierUtilisateur(@PathVariable Integer id,
            @Valid @RequestBody ModificationUtilisateurRequest demande) {
        Utilisateur utilisateur = utilisateurService.modifierUtilisateur(id,
            demande.nom(), demande.prenom(), demande.courriel(), demande.codeRole());
        return new ModificationResponse(new UtilisateurResponse(
            utilisateur.getIdUtilisateur(), utilisateur.getNom(), utilisateur.getPrenom(),
            utilisateur.getCourriel(), utilisateur.getRole().getCodeRole(), utilisateur.getEstActif()));
    }

    @PatchMapping("/{id}/statut")
    public UtilisateurResponse changerStatut(@PathVariable Integer id,
            @Valid @RequestBody StatutUtilisateurRequest demande, Authentication authentication) {
        Utilisateur utilisateur = utilisateurService.changerStatut(id, demande.estActif(),
            demande.statutActuel(), authentication.getName());
        return new UtilisateurResponse(utilisateur.getIdUtilisateur(), utilisateur.getNom(),
            utilisateur.getPrenom(), utilisateur.getCourriel(), utilisateur.getRole().getCodeRole(),
            utilisateur.getEstActif());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimerUtilisateur(@PathVariable Integer id,
            @Valid @RequestBody SuppressionUtilisateurRequest demande, Authentication authentication) {
        utilisateurService.supprimerUtilisateur(id, demande.confirmationCourriel(), authentication.getName());
        return ResponseEntity.noContent().build();
    }

    public record ModificationResponse(UtilisateurResponse utilisateur) {}

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> gererErreurMetier(ResponseStatusException erreur) {
        return ResponseEntity.status(erreur.getStatusCode()).body(Map.of("message",
            erreur.getReason() == null ? "Opération refusée." : erreur.getReason()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> gererValidation(MethodArgumentNotValidException erreur) {
        return ResponseEntity.badRequest().body(Map.of("message",
            "Les champs obligatoires sont manquants ou invalides. Vérifiez les informations, le statut ou le courriel de confirmation."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> gererDonneesInvalides(
            IllegalArgumentException exception) {

        return ResponseEntity.badRequest().body(
                Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> gererConflit(jakarta.servlet.http.HttpServletRequest requete) {
        if ("DELETE".equals(requete.getMethod())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                "Suppression refusée : des données liées empêchent la suppression. Utilisez Désactiver pour conserver l'historique."));
        }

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