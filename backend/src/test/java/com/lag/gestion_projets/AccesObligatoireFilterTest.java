package com.lag.gestion_projets;

import com.lag.gestion_projets.config.VerificationCompteFilter;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.UtilisateurRepository;
import java.time.*;
import java.util.*;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccesObligatoireFilterTest {
    final Clock clock=Clock.fixed(Instant.parse("2026-12-01T15:00:00Z"),ZoneOffset.UTC);
    final UtilisateurRepository repo=mock(UtilisateurRepository.class,withSettings().mockMaker("mock-maker-subclass"));
    final FilterChain chain=mock(FilterChain.class,withSettings().mockMaker("mock-maker-subclass"));
    Utilisateur u; MockHttpServletRequest req; MockHttpServletResponse res;
    @BeforeEach void preparer() {
        Role role=new Role(); role.setCodeRole("EMPLOYE"); u=new Utilisateur(); u.setRole(role);
        u.setCourriel("e@lag.ca"); u.setChangementMotDePasseRequis(true); u.setAccesProvisoireConsomme(true);
        u.setVersionAcces(1); u.setAccesProvisoireExpireLe(LocalDateTime.now(clock).plusHours(1));
        when(repo.findById(7)).thenReturn(Optional.of(u));
        req=new MockHttpServletRequest(); res=new MockHttpServletResponse();
        req.getSession().setAttribute("LAG_ID_UTILISATEUR",7);
        req.getSession().setAttribute("LAG_VERSION_ACCES",1L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("e@lag.ca","",List.of(new SimpleGrantedAuthority("ROLE_EMPLOYE"))));
    }
    @AfterEach void nettoyer() { SecurityContextHolder.clearContext(); }
    void appeler(String path) throws Exception { req.setServletPath(path); new VerificationCompteFilter(repo,clock).doFilter(req,res,chain); }
    @Test void bloqueApiMetier() throws Exception { appeler("/api/mes-taches"); assertEquals(403,res.getStatus()); verifyNoInteractions(chain); }
    @Test void redirigePageMetier() throws Exception { appeler("/employe/mes-taches.html"); assertEquals("/changer-mot-de-passe.html",res.getRedirectedUrl()); verifyNoInteractions(chain); }
    @Test void autorisePageDeChangement() throws Exception { appeler("/changer-mot-de-passe.html"); verify(chain).doFilter(req,res); }
    @Test void autoriseApiDeChangement() throws Exception { appeler("/api/mot-de-passe"); verify(chain).doFilter(req,res); }
    @Test void autoriseCsrf() throws Exception { appeler("/api/csrf"); verify(chain).doFilter(req,res); }
    @Test void invalideSessionApresRenouvellement() throws Exception { u.setVersionAcces(2); appeler("/api/mot-de-passe"); assertEquals(401,res.getStatus()); assertNull(req.getSession(false)); }
    @Test void refuseMarqueurAbsentSurCompteReinitialise() throws Exception { req.getSession().removeAttribute("LAG_VERSION_ACCES"); appeler("/api/mot-de-passe"); assertEquals(401,res.getStatus()); }
    @Test void refuseSessionProvisoireExpiree() throws Exception { u.setAccesProvisoireExpireLe(LocalDateTime.now(clock)); appeler("/api/mot-de-passe"); assertEquals(401,res.getStatus()); }
    @Test void accesApresChangement() throws Exception { u.setChangementMotDePasseRequis(false); u.setVersionAcces(2); req.getSession().setAttribute("LAG_VERSION_ACCES",2L); appeler("/api/mes-taches"); verify(chain).doFilter(req,res); }
}
