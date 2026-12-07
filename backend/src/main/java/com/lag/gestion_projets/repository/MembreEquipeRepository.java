package com.lag.gestion_projets.repository;

import com.lag.gestion_projets.entity.*;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface MembreEquipeRepository
  extends JpaRepository<MembreEquipe, MembreEquipeId>
{
  interface Ligne {
    Integer getIdEquipe();
    Integer getIdEmploye();
    String getPrenom();
    String getNom();
    String getCourriel();
    Boolean getEstActif();
    String getCodeRole();
  }

  @Query(
    """
    select m.idEquipe as idEquipe,u.idUtilisateur as idEmploye,u.prenom as prenom,u.nom as nom,
           u.courriel as courriel,u.estActif as estActif,u.role.codeRole as codeRole
    from MembreEquipe m join Equipe e on e.idEquipe = m.idEquipe
    join Utilisateur u on u.idUtilisateur = m.idEmploye
    where e.projet.idProjet = :id order by u.prenom,u.nom,u.idUtilisateur
    """
  )
  List<Ligne> listerProjet(@Param("id") Integer id);

  @Modifying
  @Query("delete from MembreEquipe m where m.idEquipe = :id")
  int retirerEquipe(@Param("id") Integer id);

  @Modifying
  @Query(
    "delete from MembreEquipe m where m.idEquipe = :equipe and m.idEmploye = :employe"
  )
  int retirer(
    @Param("equipe") Integer equipe,
    @Param("employe") Integer employe
  );
}
