package com.lag.gestion_projets.repository;

import com.lag.gestion_projets.entity.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;

public interface UtilisateurRepository
        extends JpaRepository<Utilisateur, Integer> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from Utilisateur u where u.idUtilisateur = :id")
    Optional<Utilisateur> findByIdPourModification(@org.springframework.data.repository.query.Param("id") Integer id);

    long countByRole_CodeRoleAndEstActifTrue(String codeRole);

    @org.springframework.data.jpa.repository.Query("select (count(p) > 0) from Projet p where p.gestionnaire.idUtilisateur = :id")
    boolean possedeProjets(@org.springframework.data.repository.query.Param("id") Integer id);

    @org.springframework.data.jpa.repository.Query("select (count(a) > 0) from AffectationTache a where a.idEmploye = :id")
    boolean possedeAffectations(@org.springframework.data.repository.query.Param("id") Integer id);

    @org.springframework.data.jpa.repository.Query("select (count(f) > 0) from FeuilleTemps f left join f.approbateur a where f.employe.idUtilisateur = :id or a.idUtilisateur = :id")
    boolean possedeFeuillesOuApprobations(@org.springframework.data.repository.query.Param("id") Integer id);

    boolean existsByCourriel(String courriel);

    boolean existsByCourrielAndIdUtilisateurNot(String courriel, Integer idUtilisateur);

    Optional<Utilisateur> findByCourriel(String courriel);

    List<Utilisateur> findByRole_CodeRoleAndEstActifTrueOrderByPrenomAscNomAsc(
    String codeRole
    );
}