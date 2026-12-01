package com.lag.gestion_projets.service;

import com.lag.gestion_projets.entity.Role;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.RoleRepository;
import com.lag.gestion_projets.repository.UtilisateurRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class UtilisateurService {

    private final UtilisateurRepository utilisateurRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UtilisateurService(
            UtilisateurRepository utilisateurRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder) {

        this.utilisateurRepository = utilisateurRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Utilisateur creerUtilisateur(
            String nom,
            String prenom,
            String courriel,
            String motDePasse,
            String codeRole,
            Boolean estActif) {

        nom = verifierTexte(nom, "Le nom", 50);
        prenom = verifierTexte(prenom, "Le prénom", 50);
        courriel = verifierTexte(courriel, "Le courriel", 100)
                .toLowerCase(Locale.ROOT);

        if (motDePasse == null || motDePasse.isBlank()) {
            throw new IllegalArgumentException(
                    "Le mot de passe est obligatoire.");
        }

        if (motDePasse.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(
                    "Le mot de passe dépasse la limite de 72 octets de BCrypt.");
        }

        if (utilisateurRepository.existsByCourriel(courriel)) {
            throw new IllegalArgumentException(
                    "Ce courriel est déjà utilisé.");
        }

        String roleRecherche = verifierTexte(codeRole, "Le rôle", 20)
                .toUpperCase(Locale.ROOT);

        Role role = roleRepository.findByCodeRole(roleRecherche)
                .orElseThrow(() ->
                        new IllegalArgumentException("Le rôle est introuvable."));

        Utilisateur utilisateur = new Utilisateur();
        utilisateur.setNom(nom);
        utilisateur.setPrenom(prenom);
        utilisateur.setCourriel(courriel);
        utilisateur.setRole(role);
        utilisateur.setEstActif(estActif == null ? true : estActif);

        utilisateur.setMotDePasseHash(
                passwordEncoder.encode(motDePasse));

        return utilisateurRepository.save(utilisateur);
    }

    @Transactional
    public Utilisateur modifierUtilisateur(Integer id, String nom, String prenom,
            String courriel, String codeRole) {
        Utilisateur utilisateur = utilisateurRepository.findById(id)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Compte introuvable."));
        nom = verifierTexte(nom, "Le nom", 50);
        prenom = verifierTexte(prenom, "Le prénom", 50);
        courriel = verifierTexte(courriel, "Le courriel", 100).toLowerCase(Locale.ROOT);
        String roleRecherche = verifierTexte(codeRole, "Le rôle", 20).toUpperCase(Locale.ROOT);
        if (!java.util.Set.of("ADMIN", "GESTIONNAIRE", "EMPLOYE").contains(roleRecherche)) {
            throw new IllegalArgumentException("Le rôle est invalide.");
        }
        if (utilisateurRepository.existsByCourrielAndIdUtilisateurNot(courriel, id)) {
            throw new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.CONFLICT, "Ce courriel est déjà utilisé.");
        }
        Role role = roleRepository.findByCodeRole(roleRecherche)
            .orElseThrow(() -> new IllegalArgumentException("Le rôle est introuvable."));
        utilisateur.setNom(nom);
        utilisateur.setPrenom(prenom);
        utilisateur.setCourriel(courriel);
        utilisateur.setRole(role);
        // Le statut et le mot de passe sont volontairement conservés.
        // flush permet de traduire aussi un conflit d'unicité concurrent en HTTP 409.
        return utilisateurRepository.saveAndFlush(utilisateur);
    }

    private String verifierTexte(
            String valeur, String champ, int longueurMax) {

        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(
                    champ + " est obligatoire.");
        }

        String texte = valeur.trim();

        if (texte.length() > longueurMax) {
            throw new IllegalArgumentException(
                    champ + " dépasse " + longueurMax + " caractères.");
        }

        return texte;
    }
}