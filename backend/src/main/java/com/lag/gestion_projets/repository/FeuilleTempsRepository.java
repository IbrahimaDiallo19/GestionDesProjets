package com.lag.gestion_projets.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lag.gestion_projets.entity.FeuilleTemps;

import jakarta.persistence.LockModeType;

public interface FeuilleTempsRepository
        extends JpaRepository<FeuilleTemps, Integer> {

    /**
     * La feuille unique d'un employé pour un projet et une semaine (US-15),
     * lue avec un verrou : elle ne peut pas changer de statut pendant la saisie.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<FeuilleTemps>
        findByEmploye_IdUtilisateurAndProjet_IdProjetAndSemaineDebut(
            Integer idEmploye,
            Integer idProjet,
            LocalDate semaineDebut
        );

    /** Toutes les feuilles d'un employé pour une semaine, tous projets (total hebdomadaire). */
    @Query("""
        select f from FeuilleTemps f
        join fetch f.projet p
        where f.employe.idUtilisateur = :idEmploye
          and f.semaineDebut = :semaineDebut
        order by p.codeProjet asc
        """)
    List<FeuilleTemps> trouverSemaineEmploye(
        @Param("idEmploye") Integer idEmploye,
        @Param("semaineDebut") LocalDate semaineDebut
    );

    /** Historique d'un employé, de la plus récente à la plus ancienne (L1.3). */
    @Query("""
        select f from FeuilleTemps f
        join fetch f.projet p
        where f.employe.idUtilisateur = :idEmploye
        order by f.semaineDebut desc, p.codeProjet asc
        """)
    List<FeuilleTemps> trouverHistoriqueEmploye(
        @Param("idEmploye") Integer idEmploye
    );

    /**
     * Feuilles des projets d'un gestionnaire pour un statut donné (L1.4).
     * Un gestionnaire ne traite que les feuilles de ses propres projets (US-16).
     */
    @Query("""
        select f from FeuilleTemps f
        join fetch f.projet p
        join fetch f.employe e
        where p.gestionnaire.idUtilisateur = :idGestionnaire
          and f.statutFeuille = :statut
        order by f.semaineDebut asc, e.nom asc
        """)
    List<FeuilleTemps> trouverPourGestionnaire(
        @Param("idGestionnaire") Integer idGestionnaire,
        @Param("statut") String statut
    );

    /** Compteur des feuilles à approuver d'un gestionnaire (L1.6). */
    @Query("""
        select count(f) from FeuilleTemps f
        where f.projet.gestionnaire.idUtilisateur = :idGestionnaire
          and f.statutFeuille = 'SOUMISE'
        """)
    long compterSoumisesPourGestionnaire(
        @Param("idGestionnaire") Integer idGestionnaire
    );

    /** Toutes les feuilles des projets d'un gestionnaire, sauf les brouillons. */
    @Query("""
        select f from FeuilleTemps f
        join fetch f.projet p
        join fetch f.employe e
        where p.gestionnaire.idUtilisateur = :idGestionnaire
          and f.statutFeuille <> 'BROUILLON'
        order by f.semaineDebut desc, e.nom asc
        """)
    List<FeuilleTemps> trouverToutesPourGestionnaire(
        @Param("idGestionnaire") Integer idGestionnaire
    );

    /**
     * Lit une feuille en la verrouillant jusqu'à la fin de la transaction :
     * deux décisions simultanées sur la même feuille sont impossibles.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select f from FeuilleTemps f
        where f.idFeuille = :idFeuille
        """)
    Optional<FeuilleTemps> verrouiller(
        @Param("idFeuille") Integer idFeuille
    );
}
