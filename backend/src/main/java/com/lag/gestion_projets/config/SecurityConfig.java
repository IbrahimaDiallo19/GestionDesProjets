package com.lag.gestion_projets.config;

import com.lag.gestion_projets.service.ConnexionService;
import com.lag.gestion_projets.repository.UtilisateurRepository;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.authentication.ProviderManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

@Configuration
public class SecurityConfig {

    private static final Logger log =
            LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            ConnexionService connexionService,
            PasswordEncoder passwordEncoder,
            UtilisateurRepository utilisateurRepository,
            com.lag.gestion_projets.service.MotDePasseService motsDePasse, java.time.Clock horloge) throws Exception {

        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(connexionService) {

            @Override
            protected void additionalAuthenticationChecks(
                    UserDetails utilisateur,
                    UsernamePasswordAuthenticationToken authentication)
                    throws AuthenticationException {

                // Vérification habituelle du mot de passe.
                super.additionalAuthenticationChecks(
                        utilisateur, authentication);

                if (!(authentication.getDetails()
                        instanceof DetailsConnexion details)) {
                    throw new BadCredentialsException(
                            "Espace de connexion manquant.");
                }

                String roleAttendu = switch (details.espace) {
                    case "admin" -> "ROLE_ADMIN";
                    case "gestionnaire" -> "ROLE_GESTIONNAIRE";
                    case "employe" -> "ROLE_EMPLOYE";
                    default -> "";
                };

                boolean roleAutorise =
                        !roleAttendu.isEmpty()
                        && utilisateur.getAuthorities().stream()
                            .anyMatch(autorite ->
                                roleAttendu.equals(
                                    autorite.getAuthority()));

                if (!roleAutorise) {
                    throw new BadCredentialsException(
                            "Ce compte ne correspond pas à cet espace.");
                }
                details.connexion = motsDePasse.verifierEtConsommer(utilisateur.getUsername(),
                    authentication.getCredentials().toString(), roleAttendu);

            }
        };

        provider.setPasswordEncoder(passwordEncoder);

        
            http
              .authenticationManager(new ProviderManager(provider))
              .addFilterBefore(new VerificationCompteFilter(utilisateurRepository, horloge), AuthorizationFilter.class)

            .authorizeHttpRequests(acces -> acces
                .requestMatchers(
                    "/",
                    "/index.html",
                    "/css/**",
                    "/js/**",
                    "/images/**",
                    "/favicon.ico",
                    "/error",
                    "/api/csrf",
                    "/employe/connexion.html",
                    "/gestionnaire/connexion.html",
                    "/admin/connexion.html"
                ).permitAll()

                .requestMatchers("/admin/**")
                    .hasRole("ADMIN")

                .requestMatchers("/gestionnaire/**")
                    .hasRole("GESTIONNAIRE")

                .requestMatchers("/employe/**")
                    .hasRole("EMPLOYE")

                .requestMatchers(
                    "/api/utilisateurs",
                    "/api/utilisateurs/**"
                ).hasRole("ADMIN")

                .requestMatchers(
                    "/api/projets",
                    "/api/projets/**"
                ).hasAnyRole("ADMIN", "GESTIONNAIRE")

                .requestMatchers(
                    "/api/mes-taches",
                    "/api/mes-taches/**"
                ).hasRole("EMPLOYE")

                // Saisie des heures et feuilles de temps : réservées à l'employé (L1.2, L1.3).
                .requestMatchers(
                    "/api/saisies",
                    "/api/saisies/**",
                    "/api/feuilles",
                    "/api/feuilles/**"
                ).hasRole("EMPLOYE")

                // Approbation des feuilles : réservée au gestionnaire (L1.4).
                .requestMatchers(
                    "/api/approbations",
                    "/api/approbations/**"
                ).hasRole("GESTIONNAIRE")

                // Suivi des heures réelles et des écarts (L1.5).
                .requestMatchers(
                    "/api/suivi",
                    "/api/suivi/**"
                ).hasAnyRole("ADMIN", "GESTIONNAIRE")

                .requestMatchers("/api/modeles", "/api/modeles/**")
                    .hasAnyRole("ADMIN", "GESTIONNAIRE")

                .requestMatchers("/api/commentaires/**").hasAnyRole("ADMIN", "GESTIONNAIRE", "EMPLOYE")

                .anyRequest().authenticated()
            )

            .formLogin(connexion -> connexion
                .loginPage("/index.html")
                .loginProcessingUrl("/connexion")
                .usernameParameter("courriel")
                .passwordParameter("motDePasse")

                .authenticationDetailsSource(
                    DetailsConnexion::new
                )

                .failureHandler((request, response, exception) -> {
                    String espace = request.getParameter("espace");

                    String page = switch (
                            espace == null ? "" : espace) {
                        case "admin" ->
                            "/admin/connexion.html";
                        case "gestionnaire" ->
                            "/gestionnaire/connexion.html";
                        default ->
                            "/employe/connexion.html";
                    };

                    log.warn(
                        "Connexion refusée : espace={}, cause={}",
                        espace,
                        exception.getClass().getSimpleName()
                    );

                    response.sendRedirect(page + "?error");
                })

                .successHandler((request, response, authentication) -> {
                    DetailsConnexion details = (DetailsConnexion) authentication.getDetails();
                    request.getSession().setAttribute("LAG_ID_UTILISATEUR", details.connexion.id());
                    request.getSession().setAttribute("LAG_VERSION_ACCES", details.connexion.version());
                    if (details.connexion.changementRequis()) {
                        response.sendRedirect("/changer-mot-de-passe.html");
                        return;
                    }

                    boolean administrateur =
                        authentication.getAuthorities().stream()
                            .anyMatch(autorite ->
                                "ROLE_ADMIN".equals(
                                    autorite.getAuthority()));

                    boolean gestionnaire =
                        authentication.getAuthorities().stream()
                            .anyMatch(autorite ->
                                "ROLE_GESTIONNAIRE".equals(
                                    autorite.getAuthority()));

                    String destination;

                    if (administrateur) {
                        destination =
                            "/admin/tableau-de-bord.html";
                    } else if (gestionnaire) {
                        destination =
                            "/gestionnaire/tableau-de-bord.html";
                    } else {
                        destination =
                            "/employe/mes-taches.html";
                    }

                    log.info(
                        "Connexion réussie : compte={}, destination={}",
                        authentication.getName(),
                        destination
                    );

                    response.sendRedirect(destination);
                })

                .permitAll()
            )

            .logout(deconnexion -> deconnexion
                .logoutSuccessUrl("/index.html")
                .permitAll()
            );

        return http.build();
    }

    private static class DetailsConnexion
            extends WebAuthenticationDetails {

        private static final long serialVersionUID = 1L;

        private final String espace;
        private com.lag.gestion_projets.service.MotDePasseService.Connexion connexion;

        DetailsConnexion(HttpServletRequest request) {
            super(request);

            String valeur = request.getParameter("espace");
            this.espace = valeur == null ? "" : valeur;
        }
    }
}