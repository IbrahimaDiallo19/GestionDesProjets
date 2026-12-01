package com.lag.gestion_projets;

import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.*;
import com.lag.gestion_projets.dto.StatutUtilisateurRequest;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StatutUtilisateurTest {
    final UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class, withSettings().mockMaker("mock-maker-subclass"));
    final RoleRepository roles = mock(RoleRepository.class, withSettings().mockMaker("mock-maker-subclass"));
    final PasswordEncoder encoder = mock(PasswordEncoder.class, withSettings().mockMaker("mock-maker-subclass"));
    final UtilisateurService service = new UtilisateurService(utilisateurs, roles, encoder);
    Utilisateur preparer(boolean actif, String codeRole) {
        Role admin = new Role(); admin.setCodeRole("ADMIN");
        when(roles.verrouillerAdministration()).thenReturn(Optional.of(admin));
        Role role = new Role(); role.setCodeRole(codeRole);
        Utilisateur u = new Utilisateur(); u.setRole(role); u.setCourriel("cible@lag.ca");
        u.setNom("Cible"); u.setPrenom("Test"); u.setEstActif(actif); u.setMotDePasseHash("hash-conserve");
        when(utilisateurs.findByIdPourModification(3)).thenReturn(Optional.of(u));
        when(utilisateurs.saveAndFlush(u)).thenReturn(u);
        return u;
    }
    @Test void desactiveSansEffacerLeCompteNiLeMotDePasse() {
        var u=preparer(true,"EMPLOYE");
        service.changerStatut(3,false,true,"admin@lag.ca");
        assertFalse(u.getEstActif()); assertEquals("hash-conserve",u.getMotDePasseHash());
        assertEquals("Cible",u.getNom()); assertEquals("EMPLOYE",u.getRole().getCodeRole());
        verifyNoInteractions(encoder); verify(utilisateurs,never()).delete(any());
    }
    @Test void reactiveAvecLeMemeMotDePasse() {
        var u=preparer(false,"EMPLOYE"); service.changerStatut(3,true,false,"admin@lag.ca");
        assertTrue(u.getEstActif()); assertEquals("hash-conserve",u.getMotDePasseHash());
    }
    @Test void refuseStatutPerimeSansEcraserLaDecision() {
        var u=preparer(false,"EMPLOYE");
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.changerStatut(3,false,true,"admin@lag.ca")).getStatusCode().value());
        assertFalse(u.getEstActif()); verify(utilisateurs,never()).saveAndFlush(any());
    }
    @Test void refuseSaPropreDesactivation() {
        var u=preparer(true,"ADMIN");
        assertEquals(409,assertThrows(ResponseStatusException.class,()->service.changerStatut(3,false,true,"CIBLE@LAG.CA")).getStatusCode().value());
        assertTrue(u.getEstActif()); verify(utilisateurs,never()).saveAndFlush(any());
    }
    @Test void refuseDeDesactiverLeDernierAdministrateur() {
        var u=preparer(true,"ADMIN"); when(utilisateurs.countByRole_CodeRoleAndEstActifTrue("ADMIN")).thenReturn(1L);
        assertThrows(ResponseStatusException.class,()->service.changerStatut(3,false,true,"autre@lag.ca"));
        assertTrue(u.getEstActif());
    }
    @Test void desactiveUnAdministrateurSiUnAutreEstActif() {
        var u=preparer(true,"ADMIN"); when(utilisateurs.countByRole_CodeRoleAndEstActifTrue("ADMIN")).thenReturn(2L);
        service.changerStatut(3,false,true,"autre@lag.ca"); assertFalse(u.getEstActif());
    }
    @Test void refuseAussiDeRetirerLeRoleDuDernierAdministrateur() {
        var u=preparer(true,"ADMIN"); Role role=new Role(); role.setCodeRole("EMPLOYE");
        when(roles.findByCodeRole("EMPLOYE")).thenReturn(Optional.of(role));
        when(utilisateurs.countByRole_CodeRoleAndEstActifTrue("ADMIN")).thenReturn(1L);
        assertThrows(ResponseStatusException.class,()->service.modifierUtilisateur(3,"Nouveau","Test","cible@lag.ca","EMPLOYE"));
        assertEquals("ADMIN",u.getRole().getCodeRole()); assertEquals("Cible",u.getNom());
    }
    @Test void refuseCompteAbsent() {
        preparer(true,"EMPLOYE"); when(utilisateurs.findByIdPourModification(99)).thenReturn(Optional.empty());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.changerStatut(99,false,true,"admin@lag.ca")).getStatusCode().value());
    }
    @Test void activeUnAncienCompteSansStatutExplicite() {
        var u=preparer(false,"EMPLOYE"); u.setEstActif(null);
        service.changerStatut(3,true,false,"admin@lag.ca"); assertTrue(u.getEstActif());
    }
    @Test void exigeDeuxStatutsExplicites() {
        try(var factory=Validation.buildDefaultValidatorFactory()) {
            assertEquals(2,factory.getValidator().validate(new StatutUtilisateurRequest(null,null)).size());
        }
        assertThrows(IllegalArgumentException.class,()->service.changerStatut(3,null,true,"admin@lag.ca"));
    }
    @Test void connexionRefuseCompteDesactiveEtAccepteCompteReactive() {
        var u=preparer(false,"EMPLOYE");when(utilisateurs.findByCourriel("cible@lag.ca")).thenReturn(Optional.of(u));
        var connexion=new ConnexionService(utilisateurs);
        assertFalse(connexion.loadUserByUsername("cible@lag.ca").isEnabled());
        u.setEstActif(true);assertTrue(connexion.loadUserByUsername("cible@lag.ca").isEnabled());
    }
}
