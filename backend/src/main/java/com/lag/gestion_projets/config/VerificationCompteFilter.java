package com.lag.gestion_projets.config;

import com.lag.gestion_projets.repository.UtilisateurRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

// Instancié dans SecurityConfig, pas de @Component : pas de double exécution.
public class VerificationCompteFilter extends OncePerRequestFilter {
    private final UtilisateurRepository utilisateurs;
    private final java.time.Clock horloge;
    public VerificationCompteFilter(UtilisateurRepository utilisateurs) { this(utilisateurs, java.time.Clock.systemUTC()); }
    public VerificationCompteFilter(UtilisateurRepository utilisateurs, java.time.Clock horloge) {
        this.utilisateurs = utilisateurs; this.horloge = horloge;
    }
    private String chemin(HttpServletRequest request) {
        String path = request.getServletPath();
        return path.isEmpty() ? request.getRequestURI().substring(request.getContextPath().length()) : path;
    }
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String chemin = chemin(request);
        return chemin.startsWith("/css/") || chemin.startsWith("/js/") || chemin.startsWith("/images/")
            || chemin.equals("/favicon.ico") || chemin.equals("/api/csrf") || chemin.equals("/error");
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
            var sessionCourante = request.getSession();
            Integer id = (Integer) sessionCourante.getAttribute("LAG_ID_UTILISATEUR");
            var compte = id == null ? utilisateurs.findByCourriel(auth.getName()) : utilisateurs.findById(id);
            if (id == null && compte.isPresent()) {
                sessionCourante.setAttribute("LAG_ID_UTILISATEUR", compte.get().getIdUtilisateur());
            }
            boolean valide = compte.isPresent()
                && compte.get().getCourriel().equalsIgnoreCase(auth.getName())
                && Boolean.TRUE.equals(compte.get().getEstActif())
                && auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals(
                    "ROLE_" + compte.get().getRole().getCodeRole()));
            if (valide) {
                var u = compte.get();
                Object version = sessionCourante.getAttribute("LAG_VERSION_ACCES");
                if (version == null && u.getVersionAcces() == 0 && !u.isChangementMotDePasseRequis()) {
                    sessionCourante.setAttribute("LAG_VERSION_ACCES", 0L); version = 0L;
                }
                valide = version instanceof Long v && v == u.getVersionAcces();
                if (u.isChangementMotDePasseRequis()) {
                    valide = valide && u.isAccesProvisoireConsomme() && u.getAccesProvisoireExpireLe() != null
                        && u.getAccesProvisoireExpireLe().isAfter(java.time.LocalDateTime.now(horloge));
                }
            }
            if (!valide) {
                SecurityContextHolder.clearContext();
                var session = request.getSession(false);
                if (session != null) session.invalidate();
                if (chemin(request).startsWith("/api/")) {
                    response.setStatus(401);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"message\":\"Votre compte a changé. Reconnectez-vous.\"}");
                } else response.sendRedirect(request.getContextPath() + "/index.html");
                return;
            }
            if (compte.get().isChangementMotDePasseRequis()) {
                String chemin = chemin(request);
                if (!chemin.equals("/changer-mot-de-passe.html") && !chemin.equals("/api/mot-de-passe") && !chemin.equals("/logout")) {
                    if (chemin.startsWith("/api/")) {
                        response.setStatus(403); response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write("{\"message\":\"Changez votre mot de passe avant d'accéder à l'application.\"}");
                    } else response.sendRedirect(request.getContextPath()+"/changer-mot-de-passe.html");
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }
}
