package com.lag.gestion_projets;

import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.UtilisateurService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SuppressionUtilisateurTest {
    final UtilisateurRepository utilisateurs = mock(UtilisateurRepository.class, withSettings().mockMaker("mock-maker-subclass"));
    final RoleRepository roles = mock(RoleRepository.class, withSettings().mockMaker("mock-maker-subclass"));
    final PasswordEncoder encoder = mock(PasswordEncoder.class, withSettings().mockMaker("mock-maker-subclass"));
    final UtilisateurService service = new UtilisateurService(utilisateurs,roles,encoder);
    Utilisateur preparer(String codeRole) {
        Role r=new Role();r.setCodeRole(codeRole); Role admin=new Role();admin.setCodeRole("ADMIN");
        when(roles.verrouillerAdministration()).thenReturn(Optional.of(admin));
        Utilisateur u=new Utilisateur();u.setRole(r);u.setCourriel("cible@lag.ca");u.setEstActif(true);u.setMotDePasseHash("hash");
        when(utilisateurs.findByIdPourModification(3)).thenReturn(Optional.of(u));return u;
    }
    @Test void supprimeCompteSansDonneesApresConfirmation() {
        var u=preparer("EMPLOYE");service.supprimerUtilisateur(3," CIBLE@LAG.CA ","admin@lag.ca");
        verify(utilisateurs).delete(u);verify(utilisateurs).flush();verifyNoInteractions(encoder);
    }
    @Test void refuseConfirmationIncorrecte() {
        preparer("EMPLOYE");assertThrows(IllegalArgumentException.class,()->service.supprimerUtilisateur(3,"autre@lag.ca","admin@lag.ca"));
        verify(utilisateurs,never()).delete(any());
    }
    @Test void refuseSaPropreSuppression() {
        preparer("ADMIN");assertThrows(ResponseStatusException.class,()->service.supprimerUtilisateur(3,"cible@lag.ca","cible@lag.ca"));
        verify(utilisateurs,never()).delete(any());
    }
    @Test void conserveDernierAdministrateurActif() {
        preparer("ADMIN");when(utilisateurs.countByRole_CodeRoleAndEstActifTrue("ADMIN")).thenReturn(1L);
        assertThrows(ResponseStatusException.class,()->service.supprimerUtilisateur(3,"cible@lag.ca","autre@lag.ca"));
        verify(utilisateurs,never()).delete(any());
    }
    void verifierRefusDeLien() {
        var e=assertThrows(ResponseStatusException.class,()->service.supprimerUtilisateur(3,"cible@lag.ca","admin@lag.ca"));
        assertEquals(409,e.getStatusCode().value());assertTrue(e.getReason().contains("Désactiver"));
        verify(utilisateurs,never()).delete(any());verify(utilisateurs,never()).flush();
    }
    @Test void refuseProjetLie() { preparer("GESTIONNAIRE");when(utilisateurs.possedeProjets(3)).thenReturn(true);verifierRefusDeLien(); }
    @Test void refuseAffectationLiee() { preparer("EMPLOYE");when(utilisateurs.possedeAffectations(3)).thenReturn(true);verifierRefusDeLien(); }
    @Test void refuseFeuilleOuDecisionLiee() { preparer("EMPLOYE");when(utilisateurs.possedeFeuillesOuApprobations(3)).thenReturn(true);verifierRefusDeLien(); }
    @Test void refuseCompteAbsent() {
        preparer("EMPLOYE");when(utilisateurs.findByIdPourModification(99)).thenReturn(Optional.empty());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->service.supprimerUtilisateur(99,"cible@lag.ca","admin@lag.ca")).getStatusCode().value());
    }
    @Test void propageConflitDeCleEtrangerePourRollback() {
        preparer("EMPLOYE");doThrow(new DataIntegrityViolationException("foreign key")).when(utilisateurs).flush();
        assertThrows(DataIntegrityViolationException.class,()->service.supprimerUtilisateur(3,"cible@lag.ca","admin@lag.ca"));
    }
}
