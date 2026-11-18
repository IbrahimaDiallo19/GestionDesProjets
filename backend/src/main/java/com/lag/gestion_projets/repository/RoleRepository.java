package com.lag.gestion_projets.repository;

import com.lag.gestion_projets.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, Integer> {

    Optional<Role> findByCodeRole(String codeRole);
}