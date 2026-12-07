package com.lag.gestion_projets.service;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.UtilisateurRepository;

@Service
public class MotDePasseService {
    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder encoder;
    private final Clock horloge;
    public MotDePasseService(UtilisateurRepository utilisateurs,PasswordEncoder encoder,Clock horloge) {
        this.utilisateurs=utilisateurs; this.encoder=encoder; this.horloge=horloge;
    }
    @Transactional
    public Connexion verifierEtConsommer(String courriel,String secret,String autorite) {
        Utilisateur u=utilisateurs.verrouillerParCourriel(courriel.trim().toLowerCase(Locale.ROOT))
            .orElseThrow(() -> new BadCredentialsException("Connexion refusée."));
        if (!Boolean.TRUE.equals(u.getEstActif()) || !("ROLE_"+u.getRole().getCodeRole()).equals(autorite)
                || !encoder.matches(secret,u.getMotDePasseHash())) throw new BadCredentialsException("Connexion refusée.");
        if (u.isChangementMotDePasseRequis()) {
            if (u.isAccesProvisoireConsomme() || expire(u)) throw new BadCredentialsException("Accès provisoire indisponible. Demandez son renouvellement.");
            u.setAccesProvisoireConsomme(true);
            utilisateurs.saveAndFlush(u);
        }
        return new Connexion(u.getIdUtilisateur(),u.getVersionAcces(),u.isChangementMotDePasseRequis());
    }
    @Transactional
    public Modification changer(Integer id,long version,String nouveau,String confirmation) {
        Utilisateur u=utilisateurs.findByIdPourModification(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!Boolean.TRUE.equals(u.getEstActif()) || u.getVersionAcces()!=version)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Accès remplacé. Reconnectez-vous.");
        if (!u.isChangementMotDePasseRequis() || !u.isAccesProvisoireConsomme() || expire(u))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Demandez à votre administrateur de renouveler vos accès.");
        if (nouveau==null || nouveau.codePointCount(0,nouveau.length())<12 || nouveau.getBytes(StandardCharsets.UTF_8).length>72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choisissez au moins 12 caractères et au maximum 72 octets UTF-8.");
        if (!nouveau.equals(confirmation)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Les deux mots de passe ne correspondent pas.");
        if (encoder.matches(nouveau,u.getMotDePasseHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choisissez un mot de passe différent du mot de passe provisoire.");
        u.setMotDePasseHash(encoder.encode(nouveau)); u.setChangementMotDePasseRequis(false);
        u.setAccesProvisoireExpireLe(null); u.setVersionAcces(u.getVersionAcces()+1);
        utilisateurs.saveAndFlush(u);
        String destination=switch(u.getRole().getCodeRole()) {
            case "ADMIN" -> "/admin/tableau-de-bord.html";
            case "GESTIONNAIRE" -> "/gestionnaire/tableau-de-bord.html";
            default -> "/employe/mes-taches.html";
        };
        return new Modification(u.getVersionAcces(),destination);
    }
    private boolean expire(Utilisateur u) { return u.getAccesProvisoireExpireLe()==null || !u.getAccesProvisoireExpireLe().isAfter(LocalDateTime.now(horloge)); }
    public record Connexion(Integer id,long version,boolean changementRequis) implements java.io.Serializable {}
    public record Modification(long version,String destination) {}
}
