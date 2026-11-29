package com.lag.gestion_projets.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lag.gestion_projets.entity.Projet;

public interface ProjetRepository
        extends JpaRepository<Projet, Integer> {

    boolean existsByCodeProjet(String codeProjet);

    List<Projet> findAllByOrderByIdProjetDesc();

    List<Projet> findByGestionnaire_IdUtilisateurOrderByIdProjetDesc(
        Integer idGestionnaire
    );

    @Query("""
        select p
        from Projet p
        join fetch p.gestionnaire
        where p.estTemplate = false or p.estTemplate is null
        order by p.idProjet desc
        """)
    List<Projet> trouverProjetsAvecGestionnaire();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select p from Projet p
        where p.idProjet = :idProjet
        """)
    Optional<Projet> verrouillerParIdProjet(
        @Param("idProjet") Integer idProjet
    );
}