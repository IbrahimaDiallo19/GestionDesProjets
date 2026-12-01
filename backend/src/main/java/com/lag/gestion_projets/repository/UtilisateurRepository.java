package com.lag.gestion_projets.repository;

import com.lag.gestion_projets.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface UtilisateurRepository
        extends JpaRepository<Utilisateur, Integer> {

    boolean existsByCourriel(String courriel);

    boolean existsByCourrielAndIdUtilisateurNot(String courriel, Integer idUtilisateur);

    Optional<Utilisateur> findByCourriel(String courriel);

    List<Utilisateur> findByRole_CodeRoleAndEstActifTrueOrderByPrenomAscNomAsc(
    String codeRole
    );
}