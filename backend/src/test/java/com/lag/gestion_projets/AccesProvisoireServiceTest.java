package com.lag.gestion_projets;

import com.lag.gestion_projets.dto.CreationUtilisateurRequest;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.UtilisateurRepository;
import com.lag.gestion_projets.service.*;
import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccesProvisoireServiceTest {
    final UtilisateurRepository repo=mock(UtilisateurRepository.class,withSettings().mockMaker("mock-maker-subclass"));
    final UtilisateurService comptes=mock(UtilisateurService.class,withSettings().mockMaker("mock-maker-subclass"));
    final CourrielAccesService mail=mock(CourrielAccesService.class,withSettings().mockMaker("mock-maker-subclass"));
    final PlatformTransactionManager tx=mock(PlatformTransactionManager.class,withSettings().mockMaker("mock-maker-subclass"));
    final BCryptPasswordEncoder encoder=new BCryptPasswordEncoder(4);
    final Clock clock=Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"),ZoneOffset.UTC);
    AccesProvisoireService service; Utilisateur u;
    @BeforeEach void preparer() {
        when(tx.getTransaction(any())).thenAnswer(a->new SimpleTransactionStatus());
        service=new AccesProvisoireService(comptes,repo,encoder,mail,clock,tx,24);
        u=new Utilisateur(); ReflectionTestUtils.setField(u,"idUtilisateur",7); u.setCourriel("e@lag.ca");u.setPrenom("Joël");
        Role r=new Role();r.setCodeRole("EMPLOYE");u.setRole(r);
        when(repo.findByIdPourModification(7)).thenReturn(Optional.of(u));
        when(repo.saveAndFlush(u)).thenReturn(u);
        when(repo.marquerCourriel(eq(7),anyLong(),anyString())).thenReturn(1);
        when(comptes.creerUtilisateur(any(),any(),any(),any(),any(),any())).thenReturn(u);
    }
    @Test void creationEngageeAvantEnvoiSansExposerLeSecret() {
        var resultat=service.creer(new CreationUtilisateurRequest("Conombo","Joël","e@lag.ca","EMPLOYE",true));
        var ordre=inOrder(tx,mail); ordre.verify(tx).getTransaction(any()); ordre.verify(tx).commit(any());
        var secret=ArgumentCaptor.forClass(String.class);
        ordre.verify(mail).envoyer(eq("e@lag.ca"),eq("Joël"),eq("EMPLOYE"),secret.capture(),any());
        assertTrue(encoder.matches(secret.getValue(),u.getMotDePasseHash()));
        assertFalse(resultat.toString().contains(secret.getValue()));
        assertTrue(u.isChangementMotDePasseRequis()); assertEquals(1,u.getVersionAcces());
        assertEquals(LocalDateTime.now(clock).plusHours(24),u.getAccesProvisoireExpireLe());
    }
    @Test void echecSmtpConserveLeCompteEtIndiqueLaReprise() {
        doThrow(new MailSendException("SMTP indisponible")).when(mail).envoyer(any(),any(),any(),any(),any());
        var r=service.creer(new CreationUtilisateurRequest("Conombo","Joël","e@lag.ca","EMPLOYE",true));
        assertEquals("ECHEC",r.statutCourriel()); verify(repo).saveAndFlush(u); verify(repo).marquerCourriel(7,1,"ECHEC");
    }
    @Test void rollbackNeDeclencheAucunCourriel() {
        when(repo.saveAndFlush(u)).thenThrow(new IllegalStateException("Échec stockage"));
        assertThrows(IllegalStateException.class,()->service.creer(new CreationUtilisateurRequest("N","P","e@lag.ca","EMPLOYE",true)));
        verify(tx).rollback(any()); verifyNoInteractions(mail);
    }
    @Test void motDePasseOublieReinitialiseUnComptePersonnel() {
        u.setMotDePasseHash(encoder.encode("AncienPersonnel-12345")); u.setVersionAcces(2);u.setChangementMotDePasseRequis(false);
        service.renouveler(7,"e@lag.ca");
        assertTrue(u.isChangementMotDePasseRequis()); assertFalse(u.isAccesProvisoireConsomme());assertEquals(3,u.getVersionAcces());
        assertFalse(encoder.matches("AncienPersonnel-12345",u.getMotDePasseHash()));
    }
    @Test void renouvellementRemplaceProvisoireConsomme() {
        u.setChangementMotDePasseRequis(true);u.setAccesProvisoireConsomme(true);u.setVersionAcces(1);
        service.renouveler(7,"e@lag.ca");assertEquals(2,u.getVersionAcces());assertFalse(u.isAccesProvisoireConsomme());
    }
    @Test void refuseConfirmationIncorrecteSansMutation() {
        assertThrows(ResponseStatusException.class,()->service.renouveler(7,"autre@lag.ca"));verifyNoInteractions(mail);verify(repo,never()).saveAndFlush(any());
    }
    @Test void refuseRenouvellementCompteInactif() {
        u.setEstActif(false);assertThrows(ResponseStatusException.class,()->service.renouveler(7,"e@lag.ca"));verifyNoInteractions(mail);
    }
    @Test void ancienEnvoiNeMarquePasUnAccesPlusRecent() {
        when(repo.marquerCourriel(7,1,"ENVOYE")).thenReturn(0);
        assertEquals("REMPLACE",service.renouveler(7,"e@lag.ca").statutCourriel());
    }
}
