package com.lag.gestion_projets.service;

import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.UtilisateurRepository;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class ConnexionService implements UserDetailsService {

    private final UtilisateurRepository utilisateurRepository;

    public ConnexionService(
            UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String courriel) {

        String adresse = courriel.trim().toLowerCase(Locale.ROOT);

        Utilisateur utilisateur = utilisateurRepository
                .findByCourriel(adresse)
                .orElseThrow(() ->
                        new UsernameNotFoundException("Compte introuvable"));

        return User.withUsername(utilisateur.getCourriel())
                .password(utilisateur.getMotDePasseHash())
                .roles(utilisateur.getRole().getCodeRole())
                .disabled(!Boolean.TRUE.equals(utilisateur.getEstActif()))
                .build();
    }
}