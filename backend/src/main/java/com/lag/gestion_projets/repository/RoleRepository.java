package com.lag.gestion_projets.repository;

import com.lag.gestion_projets.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Integer> {

    Optional<Role> findByCodeRole(String codeRole);

    // Verrou partagé par les changements de rôle et de statut : protège le dernier administrateur.
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from Role r where r.codeRole = 'ADMIN'")
    Optional<Role> verrouillerAdministration();
}