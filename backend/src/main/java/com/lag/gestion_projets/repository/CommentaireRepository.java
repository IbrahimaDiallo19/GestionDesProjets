package com.lag.gestion_projets.repository;

import com.lag.gestion_projets.entity.Commentaire;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface CommentaireRepository
  extends JpaRepository<Commentaire, Integer>
{
  @Query(
    "select c from Commentaire c join fetch c.auteur left join fetch c.parent where c.tache.idTache=:id order by c.idCommentaire"
  )
  List<Commentaire> lister(@Param("id") Integer id);

  @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  Optional<Commentaire> findByIdCommentaireAndTache_IdTache(
    Integer id,
    Integer tache
  );

  boolean existsByParent_IdCommentaire(Integer id);
}
