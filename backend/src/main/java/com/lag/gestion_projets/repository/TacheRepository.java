package com.lag.gestion_projets.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lag.gestion_projets.entity.Tache;

public interface TacheRepository
        extends JpaRepository<Tache, Integer> {

    List<Tache> findByProjet_IdProjetOrderByIdTacheAsc(
        Integer idProjet
    );

    Optional<Tache> findByIdTacheAndProjet_IdProjet(
        Integer idTache,
        Integer idProjet
    );

    boolean existsByTacheParente_IdTache(
        Integer idTacheParente
    );
}