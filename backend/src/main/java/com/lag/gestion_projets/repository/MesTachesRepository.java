package com.lag.gestion_projets.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.lag.gestion_projets.entity.Tache;

public interface MesTachesRepository
        extends Repository<Tache, Integer> {

    @Query("""
        select t from Tache t
        join fetch t.projet p
        where (p.estTemplate = false or p.estTemplate is null)
          and exists (
              select a.idTache from AffectationTache a
              where a.idTache = t.idTache
                and a.idEmploye = :idEmploye
          )
        order by t.idTache desc
        """)
    List<Tache> trouverTachesAffectees(
        @Param("idEmploye") Integer idEmploye
    );

    @Query("""
        select t from Tache t
        join fetch t.projet p
        where t.idTache = :idTache
          and (p.estTemplate = false or p.estTemplate is null)
          and exists (
              select a.idTache from AffectationTache a
              where a.idTache = t.idTache
                and a.idEmploye = :idEmploye
          )
        """)
    Optional<Tache> trouverTacheAffectee(
        @Param("idTache") Integer idTache,
        @Param("idEmploye") Integer idEmploye
    );

    interface Noeud {
        Integer getIdTache();
        Integer getIdProjet();
        Integer getIdTacheParente();
        BigDecimal getHeuresEstimees();
    }

    @Query("""
        select t.idTache as idTache,
               t.projet.idProjet as idProjet,
               parente.idTache as idTacheParente,
               t.heuresEstimees as heuresEstimees
        from Tache t
        left join t.tacheParente parente
        where t.projet.idProjet in :idsProjets
        """)
    List<Noeud> chargerStructure(
        @Param("idsProjets") Set<Integer> idsProjets
    );
}