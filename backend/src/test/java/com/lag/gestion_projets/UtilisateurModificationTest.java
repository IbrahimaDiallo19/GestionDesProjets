package com.lag.gestion_projets;

import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.UtilisateurService;
import com.lag.gestion_projets.dto.ModificationUtilisateurRequest;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Validation;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UtilisateurModificationTest {
    final UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class, withSettings().mockMaker("mock-maker-subclass"));
    final RoleRepository roles = mock(RoleRepository.class, withSettings().mockMaker("mock-maker-subclass"));
    final PasswordEncoder encoder = mock(PasswordEncoder.class, withSettings().mockMaker("mock-maker-subclass"));
    { Role admin = new Role(); admin.setCodeRole("ADMIN"); when(roles.verrouillerAdministration()).thenReturn(Optional.of(admin)); }
    final UtilisateurService service = new UtilisateurService(utilisateurs, roles, encoder);
    Utilisateur preparer() {
        Utilisateur u = new Utilisateur(); u.setNom("Ancien"); u.setPrenom("Nom");
        Role initial = new Role(); initial.setCodeRole("EMPLOYE"); u.setRole(initial);
        u.setCourriel("ancien@lag.ca"); u.setEstActif(false); u.setMotDePasseHash("hash-original");
        when(utilisateurs.findByIdPourModification(3)).thenReturn(Optional.of(u));
        Role r = new Role(); r.setCodeRole("GESTIONNAIRE");
        when(roles.findByCodeRole("GESTIONNAIRE")).thenReturn(Optional.of(r));
        when(utilisateurs.saveAndFlush(u)).thenReturn(u); return u;
    }
    @Test void modifieIdentiteEtRoleSansToucherAuStatutNiAuSecret() {
        Utilisateur u = preparer();
        assertSame(u, service.modifierUtilisateur(3," Diallo "," Ibrahima "," NOUVEAU@LAG.CA ","GESTIONNAIRE"));
        assertEquals("Diallo",u.getNom()); assertEquals("Ibrahima",u.getPrenom());
        assertEquals("nouveau@lag.ca",u.getCourriel()); assertEquals("GESTIONNAIRE",u.getRole().getCodeRole());
        assertFalse(u.getEstActif()); assertEquals("hash-original",u.getMotDePasseHash());
        verifyNoInteractions(encoder);
    }
    @Test void conserveSonCourrielSansFauxDoublon() {
        preparer(); service.modifierUtilisateur(3,"Diallo","Ibrahima","ancien@lag.ca","GESTIONNAIRE");
        verify(utilisateurs).existsByCourrielAndIdUtilisateurNot("ancien@lag.ca",3);
        verify(utilisateurs,never()).existsByCourriel(anyString());
    }
    @Test void refuseDoublonSansMutation() {
        Utilisateur u=preparer(); when(utilisateurs.existsByCourrielAndIdUtilisateurNot("autre@lag.ca",3)).thenReturn(true);
        var e=assertThrows(ResponseStatusException.class,()->service.modifierUtilisateur(3,"Nouveau","Nom","autre@lag.ca","GESTIONNAIRE"));
        assertEquals(409,e.getStatusCode().value()); assertEquals("Ancien",u.getNom());
        verify(utilisateurs,never()).saveAndFlush(any());
    }
    @Test void refuseCompteInexistant() {
        when(utilisateurs.findByIdPourModification(99)).thenReturn(Optional.empty());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.modifierUtilisateur(99,"N","P","n@lag.ca","ADMIN")).getStatusCode().value());
    }
    @Test void refuseRoleInconnuSansMutation() {
        Utilisateur u=preparer(); assertThrows(IllegalArgumentException.class,()->service.modifierUtilisateur(3,"N","P","n@lag.ca","INCONNU"));
        assertEquals("Ancien",u.getNom()); verify(utilisateurs,never()).saveAndFlush(any());
    }
    @Test void valideLesChampsDuDto() {
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            var validator=factory.getValidator();
            assertFalse(validator.validate(new ModificationUtilisateurRequest(" ","P","invalide","INCONNU")).isEmpty());
            assertTrue(validator.validate(new ModificationUtilisateurRequest("Diallo","Ibrahima","i@lag.ca","ADMIN")).isEmpty());
        }
    }
    @Test void changementCourrielInvalideAccesProvisoireDejaEnvoye() {
        Utilisateur u=preparer();u.setChangementMotDePasseRequis(true);u.setVersionAcces(1);
        u.setAccesProvisoireExpireLe(java.time.LocalDateTime.now().plusDays(1));u.setStatutCourriel("ENVOYE");
        service.modifierUtilisateur(3,"Nom","Prenom","nouveau@lag.ca","GESTIONNAIRE");
        assertEquals(2,u.getVersionAcces());assertNull(u.getAccesProvisoireExpireLe());
        assertTrue(u.isAccesProvisoireConsomme());assertEquals("A_RENOUVELER",u.getStatutCourriel());
    }
}
