package com.lag.gestion_projets.repository;

import com.lag.gestion_projets.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UtilisateurRepository
        extends JpaRepository<Utilisateur, Integer> {

    boolean existsByCourriel(String courriel);

    Optional<Utilisateur> findByCourriel(String courriel);
}