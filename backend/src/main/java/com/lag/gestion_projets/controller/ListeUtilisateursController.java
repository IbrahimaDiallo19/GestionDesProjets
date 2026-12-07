package com.lag.gestion_projets.controller;

import com.lag.gestion_projets.repository.UtilisateurRepository;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class ListeUtilisateursController {

    private final UtilisateurRepository utilisateurRepository;

    public ListeUtilisateursController(
            UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    @GetMapping("/api/utilisateurs")
    @Transactional(readOnly = true)
    public List<UtilisateurListeResponse> lister() {
        return utilisateurRepository.findAll()
                .stream()
                .map(utilisateur -> new UtilisateurListeResponse(
                        utilisateur.getIdUtilisateur(),
                        utilisateur.getPrenom(),
                        utilisateur.getNom(),
                        utilisateur.getCourriel(),
                        utilisateur.getRole().getCodeRole(),
                        Boolean.TRUE.equals(utilisateur.getEstActif()),
                        utilisateur.isChangementMotDePasseRequis(), utilisateur.getStatutCourriel()
                ))
                .toList();
    }

    public record UtilisateurListeResponse(
            Integer idUtilisateur,
            String prenom,
            String nom,
            String courriel,
            String codeRole,
            boolean estActif,
            boolean changementMotDePasseRequis, String statutCourriel
    ) {}
}