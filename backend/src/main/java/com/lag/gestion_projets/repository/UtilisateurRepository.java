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

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from Utilisateur u where u.courriel = :courriel")
    Optional<Utilisateur> verrouillerParCourriel(@org.springframework.data.repository.query.Param("courriel") String courriel);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("update Utilisateur u set u.statutCourriel = :statut where u.idUtilisateur = :id and u.versionAcces = :version")
    int marquerCourriel(@org.springframework.data.repository.query.Param("id") Integer id,
        @org.springframework.data.repository.query.Param("version") long version,
        @org.springframework.data.repository.query.Param("statut") String statut);
    @org.springframework.data.jpa.repository.Query("select (count(m) > 0) from MembreEquipe m where m.idEmploye = :id")
    boolean possedeEquipes(@org.springframework.data.repository.query.Param("id") Integer id);
    @org.springframework.data.jpa.repository.Query("select (count(c) > 0) from Commentaire c where c.auteur.idUtilisateur = :id")
    boolean possedeCommentaires(@org.springframework.data.repository.query.Param("id") Integer id);
}
