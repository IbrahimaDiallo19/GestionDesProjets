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
}
