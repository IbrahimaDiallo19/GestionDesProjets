package com.lag.gestion_projets.repository;

import java.util.List;
import com.lag.gestion_projets.entity.Projet;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ModeleRepository extends Repository<Projet,Integer> {
    interface Resume {
        Integer getIdModele(); String getCodeModele(); String getNom(); Integer getIdCreateur();
        String getPrenomCreateur(); String getNomCreateur(); long getNombreTaches();
    }
    interface Noeud {
        Integer getIdTache(); Integer getIdTacheParente(); Integer getIdProjetParent(); String getNomTache();
    }
    @Query("""
        select p.idProjet as idModele, p.codeProjet as codeModele, p.titre as nom,
               u.idUtilisateur as idCreateur, u.prenom as prenomCreateur, u.nom as nomCreateur,
               count(t.idTache) as nombreTaches
        from Projet p join p.gestionnaire u left join Tache t on t.projet = p
        where p.estTemplate = true
        group by p.idProjet, p.codeProjet, p.titre, u.idUtilisateur, u.prenom, u.nom
        order by p.idProjet desc
        """)
    List<Resume> lister();

    @Query("""
        select t.idTache as idTache, parent.idTache as idTacheParente,
               parent.projet.idProjet as idProjetParent, t.nomTache as nomTache
        from Tache t left join t.tacheParente parent
        where t.projet.idProjet = :idProjet order by t.idTache asc
        """)
    List<Noeud> chargerStructure(@Param("idProjet") Integer idProjet);

    @Query("""
        select (count(a) > 0) from AffectationTache a, Tache t
        where a.idTache = t.idTache and t.projet.idProjet = :idProjet
        """)
    boolean contientAffectations(@Param("idProjet") Integer idProjet);

    @Query("select (count(s) > 0) from SaisieTemps s where s.tache.projet.idProjet = :idProjet")
    boolean contientSaisies(@Param("idProjet") Integer idProjet);

    @Query("select (count(f) > 0) from FeuilleTemps f where f.projet.idProjet = :idProjet")
    boolean contientFeuilles(@Param("idProjet") Integer idProjet);

    @Modifying
    @Query("delete from Tache t where t.idTache = :idTache and t.projet.idProjet = :idProjet")
    int supprimerTache(@Param("idTache") Integer idTache, @Param("idProjet") Integer idProjet);
}
