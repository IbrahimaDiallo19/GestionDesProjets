package com.lag.gestion_projets.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lag.gestion_projets.entity.AffectationTache;
import com.lag.gestion_projets.entity.AffectationTacheId;

public interface AffectationTacheRepository
        extends JpaRepository<AffectationTache, AffectationTacheId> {

    List<AffectationTache> findByIdTache(Integer idTache);

    boolean existsByIdTacheAndIdEmploye(
        Integer idTache,
        Integer idEmploye
    );
}