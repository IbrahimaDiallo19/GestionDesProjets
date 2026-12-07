package com.lag.gestion_projets;

import com.lag.gestion_projets.config.VerificationCompteFilter;
import com.lag.gestion_projets.repository.UtilisateurRepository;
import com.lag.gestion_projets.entity.*;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VerificationCompteFilterTest {
    @AfterEach void nettoyer() { SecurityContextHolder.clearContext(); }
    void verifier(String courriel, String role, boolean autorise) throws Exception {
        verifier(courriel, role, true, autorise);
    }
    void verifier(String courriel, String role, boolean actif, boolean autorise) throws Exception {
        var repo=mock(UtilisateurRepository.class, withSettings().mockMaker("mock-maker-subclass")); var filtre=new VerificationCompteFilter(repo);
        var requete=new MockHttpServletRequest("GET","/api/utilisateurs"); requete.setServletPath("/api/utilisateurs");
        requete.getSession().setAttribute("LAG_ID_UTILISATEUR",3);
        Role r=new Role();r.setCodeRole(role); Utilisateur u=new Utilisateur();u.setCourriel(courriel);u.setRole(r);u.setEstActif(actif);
        when(repo.findById(3)).thenReturn(Optional.of(u));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            "ancien@lag.ca","",List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        var reponse=new MockHttpServletResponse();var chaine=mock(FilterChain.class, withSettings().mockMaker("mock-maker-subclass"));
        filtre.doFilter(requete,reponse,chaine);
        if(autorise) { verify(chaine).doFilter(requete,reponse); assertEquals(200,reponse.getStatus()); }
        else { assertEquals(401,reponse.getStatus()); verifyNoInteractions(chaine); assertNull(SecurityContextHolder.getContext().getAuthentication());assertNull(requete.getSession(false)); }
    }
    @Test void refuseSessionDeCompteDesactive() throws Exception { verifier("ancien@lag.ca","ADMIN",false,false); }
    @Test void conserveSessionValide() throws Exception { verifier("ancien@lag.ca","ADMIN",true); }
    @Test void refuseAncienRoleApresModification() throws Exception { verifier("ancien@lag.ca","EMPLOYE",false); }
    @Test void refuseAncienCourrielMemeSiUnAutreCompteLeReprend() throws Exception { verifier("nouveau@lag.ca","ADMIN",false); }
}
