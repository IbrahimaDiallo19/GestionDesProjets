package com.lag.gestion_projets.repository;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.lag.gestion_projets.entity.AffectationTache;
import com.lag.gestion_projets.entity.AffectationTacheId;

public interface KanbanRepository
        extends Repository<AffectationTache, AffectationTacheId> {

    interface Lien {
        Integer getIdTache();
        Integer getIdUtilisateur();
        String getPrenom();
        String getNom();
        Boolean getEstActif();
    }

    @Query("""
        select a.idTache as idTache,
               u.idUtilisateur as idUtilisateur,
               u.prenom as prenom,
               u.nom as nom,
               u.estActif as estActif
        from AffectationTache a, Utilisateur u, Tache t
        where a.idEmploye = u.idUtilisateur
          and a.idTache = t.idTache
          and t.projet.idProjet = :idProjet
        order by u.prenom, u.nom, u.idUtilisateur
        """)
    List<Lien> trouverAffectations(
        @Param("idProjet") Integer idProjet
    );
}