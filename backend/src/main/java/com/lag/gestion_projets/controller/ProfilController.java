package com.lag.gestion_projets.controller;

import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.UtilisateurRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ProfilController {

    private final UtilisateurRepository utilisateurRepository;

    public ProfilController(
            UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    @GetMapping("/api/moi")
    @Transactional(readOnly = true)
    public ProfilResponse utilisateurConnecte(Authentication authentication) {

        Utilisateur utilisateur = utilisateurRepository
                .findByCourriel(authentication.getName())
                .orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        return new ProfilResponse(
                utilisateur.getIdUtilisateur(),
                utilisateur.getPrenom(),
                utilisateur.getNom(),
                utilisateur.getCourriel(),
                utilisateur.getRole().getCodeRole()
        );
    }

    public record ProfilResponse(
            Integer idUtilisateur,
            String prenom,
            String nom,
            String courriel,
            String codeRole
    ) {
    }
}