package com.lag.gestion_projets;

import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.entity.Role;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.MotDePasseService;
import java.time.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql=false, properties={"spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"})
@Import({MotDePasseService.class,ConnexionProvisoireIntegrationTest.ConfigurationTest.class})
@Transactional(propagation=Propagation.NOT_SUPPORTED)
class ConnexionProvisoireIntegrationTest {
    @TestConfiguration static class ConfigurationTest {
        @Bean Clock horloge() { return Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"),ZoneOffset.UTC); }
        @Bean PasswordEncoder encoder() { return new BCryptPasswordEncoder(4); }
    }
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired RoleRepository roles;
    @Autowired MotDePasseService service;
    @Autowired PlatformTransactionManager manager;
    @Autowired PasswordEncoder encoder;
    @Autowired Clock clock;
    @Test void deuxConnexionsConcurrentesUneSeuleReussit() throws Exception {
        String mail="concurrence@lag.ca", secret="Temporaire-integration-123";
        new TransactionTemplate(manager).execute(tx->{
            Role role=new Role(); role.setCodeRole("EMPLOYE"); roles.saveAndFlush(role);
            Utilisateur u=new Utilisateur(); u.setNom("Test");u.setPrenom("Concurrence");u.setCourriel(mail);u.setRole(role);
            u.setMotDePasseHash(encoder.encode(secret));u.setChangementMotDePasseRequis(true);u.setVersionAcces(1);
            u.setAccesProvisoireExpireLe(LocalDateTime.now(clock).plusHours(24));utilisateurs.saveAndFlush(u);return null;
        });
        var depart=new CountDownLatch(1);var prets=new CountDownLatch(2);
        var pool=Executors.newFixedThreadPool(2);
        Callable<Boolean> connexion=()->{ prets.countDown(); if(!depart.await(5,TimeUnit.SECONDS)) throw new IllegalStateException("Départ absent");
            try { service.verifierEtConsommer(mail,secret,"ROLE_EMPLOYE");return true; }
            catch(BadCredentialsException e) { return false; }
        };
        try {
            var a=pool.submit(connexion);var b=pool.submit(connexion);assertTrue(prets.await(5,TimeUnit.SECONDS));depart.countDown();
            boolean premier=a.get(10,TimeUnit.SECONDS),second=b.get(10,TimeUnit.SECONDS);
            assertNotEquals(premier,second,"Le verrou doit laisser passer exactement une connexion.");
            assertTrue(utilisateurs.findByCourriel(mail).orElseThrow().isAccesProvisoireConsomme());
        } finally { depart.countDown();pool.shutdownNow(); }
    }
}
