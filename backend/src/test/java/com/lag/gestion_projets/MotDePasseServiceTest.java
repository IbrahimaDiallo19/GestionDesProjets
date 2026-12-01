package com.lag.gestion_projets;

import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.UtilisateurRepository;
import com.lag.gestion_projets.service.MotDePasseService;
import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MotDePasseServiceTest {
    final UtilisateurRepository repo=mock(UtilisateurRepository.class,withSettings().mockMaker("mock-maker-subclass"));
    final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder(4);
    final Clock clock=Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"),ZoneOffset.UTC);
    final MotDePasseService service=new MotDePasseService(repo,encoder,clock);
    final String temporaire="Temporaire-123456789";
    Utilisateur u;
    @BeforeEach void preparer() {
        u=new Utilisateur(); ReflectionTestUtils.setField(u,"idUtilisateur",7);
        u.setCourriel("e@lag.ca"); Role r=new Role(); r.setCodeRole("EMPLOYE"); u.setRole(r);
        u.setMotDePasseHash(encoder.encode(temporaire)); u.setChangementMotDePasseRequis(true);
        u.setVersionAcces(1); u.setAccesProvisoireExpireLe(LocalDateTime.now(clock).plusHours(24));
        when(repo.verrouillerParCourriel("e@lag.ca")).thenReturn(Optional.of(u));
        when(repo.findByIdPourModification(7)).thenReturn(Optional.of(u));
    }
    @Test void consommeUneSeuleFois() {
        var r=service.verifierEtConsommer(" E@LAG.CA ",temporaire,"ROLE_EMPLOYE");
        assertTrue(r.changementRequis()); assertTrue(u.isAccesProvisoireConsomme());
        assertThrows(BadCredentialsException.class,()->service.verifierEtConsommer("e@lag.ca",temporaire,"ROLE_EMPLOYE"));
        verify(repo,times(1)).saveAndFlush(u);
    }
    @Test void refuseExpirationExacte() {
        u.setAccesProvisoireExpireLe(LocalDateTime.now(clock));
        assertThrows(BadCredentialsException.class,()->service.verifierEtConsommer("e@lag.ca",temporaire,"ROLE_EMPLOYE"));
        assertFalse(u.isAccesProvisoireConsomme());
    }
    @Test void refuseSecretRemplaceDepuisChargementDuProfil() {
        u.setMotDePasseHash(encoder.encode("AutreTemporaire-123456"));
        assertThrows(BadCredentialsException.class,()->service.verifierEtConsommer("e@lag.ca",temporaire,"ROLE_EMPLOYE"));
    }
    @Test void refuseMauvaisEspaceSansConsommer() {
        assertThrows(BadCredentialsException.class,()->service.verifierEtConsommer("e@lag.ca",temporaire,"ROLE_ADMIN"));
        assertFalse(u.isAccesProvisoireConsomme());
    }
    @Test void refuseCompteInactif() {
        u.setEstActif(false);
        assertThrows(BadCredentialsException.class,()->service.verifierEtConsommer("e@lag.ca",temporaire,"ROLE_EMPLOYE"));
    }
    @Test void conserveConnexionDesComptesExistants() {
        u.setChangementMotDePasseRequis(false); u.setAccesProvisoireExpireLe(null);
        assertFalse(service.verifierEtConsommer("e@lag.ca",temporaire,"ROLE_EMPLOYE").changementRequis());
        assertFalse(service.verifierEtConsommer("e@lag.ca",temporaire,"ROLE_EMPLOYE").changementRequis());
    }
    void consommer() { service.verifierEtConsommer("e@lag.ca",temporaire,"ROLE_EMPLOYE"); }
    @Test void changementFinalInvalideLeSecretProvisoire() {
        consommer(); var r=service.changer(7,1,"Personnel-long-12345","Personnel-long-12345");
        assertFalse(u.isChangementMotDePasseRequis()); assertNull(u.getAccesProvisoireExpireLe());
        assertEquals(2,r.version()); assertEquals("/employe/mes-taches.html",r.destination());
        assertTrue(encoder.matches("Personnel-long-12345",u.getMotDePasseHash()));
        assertFalse(encoder.matches(temporaire,u.getMotDePasseHash()));
    }
    @Test void refuseCourteLongueur() { consommer(); assertThrows(ResponseStatusException.class,()->service.changer(7,1,"court","court")); }
    @Test void refuseMauvaiseConfirmation() { consommer(); assertThrows(ResponseStatusException.class,()->service.changer(7,1,"Personnel-long-12345","Autre-long-12345")); }
    @Test void refuseReutilisationDuProvisoire() { consommer(); assertThrows(ResponseStatusException.class,()->service.changer(7,1,temporaire,temporaire)); }
    @Test void refuseDepassementEnOctets() { consommer(); assertThrows(ResponseStatusException.class,()->service.changer(7,1,"é".repeat(40),"é".repeat(40))); }
    @Test void refuseAncienneSession() { consommer(); u.setVersionAcces(2); assertEquals(401,assertThrows(ResponseStatusException.class,()->service.changer(7,1,"Personnel-long-12345","Personnel-long-12345")).getStatusCode().value()); }
    @Test void refuseModificationSansPremiereConnexion() { assertThrows(ResponseStatusException.class,()->service.changer(7,1,"Personnel-long-12345","Personnel-long-12345")); }
}
