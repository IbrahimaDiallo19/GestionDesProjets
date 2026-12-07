package com.lag.gestion_projets.repository;

import com.lag.gestion_projets.entity.Equipe;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface EquipeRepository extends JpaRepository<Equipe, Integer> {
  List<Equipe> findByProjet_IdProjetOrderByIdEquipeAsc(Integer idProjet);
  Optional<Equipe> findByIdEquipeAndProjet_IdProjet(
    Integer idEquipe,
    Integer idProjet
  );
  boolean existsByEquipeParente_IdEquipe(Integer idEquipe);

  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query(
    "delete from Equipe e where e.idEquipe = :id and e.projet.idProjet = :projet"
  )
  int supprimer(@Param("id") Integer id, @Param("projet") Integer projet);
}
