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
    public VerificationCompteFilter(UtilisateurRepository utilisateurs) {
        this.utilisateurs = utilisateurs;
    }
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String chemin = request.getServletPath();
        return !(chemin.startsWith("/api/") || chemin.startsWith("/admin/")
            || chemin.startsWith("/gestionnaire/") || chemin.startsWith("/employe/"))
            || chemin.endsWith("/connexion.html") || chemin.equals("/api/csrf");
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
            if (!valide) {
                SecurityContextHolder.clearContext();
                var session = request.getSession(false);
                if (session != null) session.invalidate();
                if (request.getServletPath().startsWith("/api/")) {
                    response.setStatus(401);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"message\":\"Votre compte a changé. Reconnectez-vous.\"}");
                } else response.sendRedirect(request.getContextPath() + "/index.html");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
