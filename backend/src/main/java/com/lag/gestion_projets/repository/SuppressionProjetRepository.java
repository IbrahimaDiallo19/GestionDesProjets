package com.lag.gestion_projets.repository;

import java.util.List;
import jakarta.persistence.LockModeType;
import com.lag.gestion_projets.entity.*;
import org.springframework.data.repository.Repository;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface SuppressionProjetRepository extends Repository<Projet,Integer> {
    // Les lectures verrouillées voient l'état courant, même après une approbation concurrente.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select t from Tache t left join t.tacheParente parent
        where t.projet.idProjet = :id or parent.projet.idProjet = :id order by t.idTache
        """)
    List<Tache> verrouillerTaches(@Param("id") Integer id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select f from FeuilleTemps f where f.projet.idProjet = :id
        or exists (select s.idSaisie from SaisieTemps s where s.feuille = f and s.tache.projet.idProjet = :id)
        order by f.idFeuille
        """)
    List<FeuilleTemps> verrouillerFeuilles(@Param("id") Integer id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select s from SaisieTemps s where s.feuille.projet.idProjet = :id or s.tache.projet.idProjet = :id
        order by s.idSaisie
        """)
    List<SaisieTemps> verrouillerSaisies(@Param("id") Integer id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select a from AffectationTache a where a.idTache in
        (select t.idTache from Tache t where t.projet.idProjet = :id) order by a.idTache,a.idEmploye
        """)
    List<AffectationTache> verrouillerAffectations(@Param("id") Integer id);
    @Modifying
    @Query("delete from SaisieTemps s where s.feuille.projet.idProjet = :id")
    int supprimerSaisies(@Param("id") Integer id);
    @Modifying
    @Query("delete from FeuilleTemps f where f.projet.idProjet = :id")
    int supprimerFeuilles(@Param("id") Integer id);
    @Modifying
    @Query("delete from AffectationTache a where a.idTache in (select t.idTache from Tache t where t.projet.idProjet = :id)")
    int supprimerAffectations(@Param("id") Integer id);
    @Modifying
    @Query("delete from Tache t where t.idTache = :tache and t.projet.idProjet = :id")
    int supprimerTache(@Param("tache") Integer tache,@Param("id") Integer id);
    @Modifying(clearAutomatically=true,flushAutomatically=true)
    @Query("delete from Projet p where p.idProjet = :id and (p.estTemplate = false or p.estTemplate is null)")
    int supprimerProjet(@Param("id") Integer id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Equipe e left join e.equipeParente parent where e.projet.idProjet = :id or parent.projet.idProjet = :id order by e.idEquipe")
    List<Equipe> verrouillerEquipes(@Param("id") Integer id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MembreEquipe m where m.idEquipe in (select e.idEquipe from Equipe e where e.projet.idProjet = :id) order by m.idEquipe,m.idEmploye")
    List<MembreEquipe> verrouillerMembres(@Param("id") Integer id);
    @Modifying
    @Query("delete from MembreEquipe m where m.idEquipe in (select e.idEquipe from Equipe e where e.projet.idProjet = :id)")
    int supprimerMembres(@Param("id") Integer id);
    @Modifying
    @Query("delete from Equipe e where e.idEquipe = :equipe and e.projet.idProjet = :id")
    int supprimerEquipe(@Param("equipe") Integer equipe,@Param("id") Integer id);

 @Lock(LockModeType.PESSIMISTIC_WRITE)
 @Query("select c from Commentaire c left join c.parent parent left join parent.tache parentTache where c.tache.projet.idProjet=:id or parentTache.projet.idProjet=:id order by c.idCommentaire")
 List<Commentaire> verrouillerCommentaires(@Param("id")Integer id);
 @Modifying @Query("delete from Commentaire c where c.idCommentaire=:message and c.tache.projet.idProjet=:projet")
 int supprimerCommentaire(@Param("message")Integer message,@Param("projet")Integer projet);
}
