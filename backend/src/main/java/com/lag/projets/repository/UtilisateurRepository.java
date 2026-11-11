package com.lag.projets.repository;

import com.lag.projets.model.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Accès à la table "utilisateur". Spring Data JPA génère l'implémentation. */
public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    boolean existsByCourrielIgnoreCase(String courriel);

    List<Utilisateur> findAllByOrderByNomAscPrenomAsc();
}
