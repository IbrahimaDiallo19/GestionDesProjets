package com.lag.gestion_projets.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.lag.gestion_projets.entity.SaisieTemps;

import jakarta.persistence.LockModeType;

public interface SaisieTempsRepository
        extends JpaRepository<SaisieTemps, Integer> {

    /** Les lignes d'une feuille, dans l'ordre des jours (L1.3). */
    @Query("""
        select s from SaisieTemps s
        join fetch s.tache t
        where s.feuille.idFeuille = :idFeuille
        order by s.dateTravail asc, s.idSaisie asc
        """)
    List<SaisieTemps> trouverParFeuille(
        @Param("idFeuille") Integer idFeuille
    );

    /** Les saisies d'un employé sur une période, tous projets (L1.2). */
    @Query("""
        select s from SaisieTemps s
        join fetch s.feuille f
        join fetch s.tache t
        join fetch t.projet p
        where f.employe.idUtilisateur = :idEmploye
          and s.dateTravail between :debut and :fin
        order by s.dateTravail desc, s.idSaisie desc
        """)
    List<SaisieTemps> trouverPourEmploye(
        @Param("idEmploye") Integer idEmploye,
        @Param("debut") LocalDate debut,
        @Param("fin") LocalDate fin
    );

    /** Lit une saisie et verrouille sa feuille (modification ou suppression, US-14). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select s from SaisieTemps s
        join fetch s.feuille f
        where s.idSaisie = :idSaisie
        """)
    java.util.Optional<SaisieTemps> verrouillerAvecFeuille(
        @Param("idSaisie") Integer idSaisie
    );

    /** Empêche de supprimer une tâche ou un projet qui porte déjà des heures. */
    boolean existsByTache_IdTache(Integer idTache);

    /** Total d'heures de chaque feuille d'un employé (historique, L1.3). */
    interface TotalParFeuille {
        Integer getIdFeuille();
        BigDecimal getTotal();
    }

    @Query("""
        select s.feuille.idFeuille as idFeuille,
               sum(s.heures) as total
        from SaisieTemps s
        where s.feuille.employe.idUtilisateur = :idEmploye
        group by s.feuille.idFeuille
        """)
    List<TotalParFeuille> totaliserParFeuille(
        @Param("idEmploye") Integer idEmploye
    );

    /** Total d'heures de plusieurs feuilles (liste d'approbation, L1.4). */
    @Query("""
        select s.feuille.idFeuille as idFeuille,
               sum(s.heures) as total
        from SaisieTemps s
        where s.feuille.idFeuille in :idsFeuilles
        group by s.feuille.idFeuille
        """)
    List<TotalParFeuille> totaliserFeuilles(
        @Param("idsFeuilles") Set<Integer> idsFeuilles
    );

    /** Nombre de lignes d'une feuille (une feuille brouillon vide est retirée). */
    long countByFeuille_IdFeuille(Integer idFeuille);

    /**
     * Total déjà saisi par un employé pour une journée, tous projets,
     * sans compter la saisie en cours de modification.
     */
    @Query("""
        select coalesce(sum(s.heures), cast(0 as BigDecimal))
        from SaisieTemps s
        where s.feuille.employe.idUtilisateur = :idEmploye
          and s.dateTravail = :dateTravail
          and (:idExclu is null or s.idSaisie <> :idExclu)
        """)
    BigDecimal totaliserJournee(
        @Param("idEmploye") Integer idEmploye,
        @Param("dateTravail") LocalDate dateTravail,
        @Param("idExclu") Integer idExclu
    );

    /**
     * Heures réelles par tâche finale (L1.5) : toutes les saisies, approuvées
     * ou non, chacune comptée une seule fois ; les heures approuvées à part.
     */
    interface HeuresParTache {
        Integer getIdTache();
        BigDecimal getHeuresReelles();
        BigDecimal getHeuresApprouvees();
    }

    @Query("""
        select t.idTache as idTache,
               sum(s.heures) as heuresReelles,
               sum(case when f.statutFeuille = 'APPROUVEE'
                        then s.heures else cast(0 as BigDecimal) end) as heuresApprouvees
        from SaisieTemps s
        join s.tache t
        join s.feuille f
        where t.projet.idProjet in :idsProjets
        group by t.idTache
        """)
    List<HeuresParTache> totaliserParTache(
        @Param("idsProjets") Set<Integer> idsProjets
    );

    /** Heures d'un seul employé par tâche (colonne « Heures effectuées », L1.6). */
    @Query("""
        select s.tache.idTache as idTache,
               sum(s.heures) as heuresReelles,
               sum(case when f.statutFeuille = 'APPROUVEE'
                        then s.heures else cast(0 as BigDecimal) end) as heuresApprouvees
        from SaisieTemps s
        join s.feuille f
        where f.employe.idUtilisateur = :idEmploye
        group by s.tache.idTache
        """)
    List<HeuresParTache> totaliserParTachePourEmploye(
        @Param("idEmploye") Integer idEmploye
    );

    /** Un projet contient-il des heures approuvées ? (protection US-04, lot 2) */
    @Query("""
        select case when count(s) > 0 then true else false end
        from SaisieTemps s
        where s.tache.projet.idProjet = :idProjet
          and s.feuille.statutFeuille = 'APPROUVEE'
        """)
    boolean projetAHeuresApprouvees(
        @Param("idProjet") Integer idProjet
    );
}
