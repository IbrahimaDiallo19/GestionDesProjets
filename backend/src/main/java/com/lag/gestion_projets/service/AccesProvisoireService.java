package com.lag.gestion_projets.service;

import java.security.SecureRandom;
import java.time.*;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.dto.CreationUtilisateurRequest;
import com.lag.gestion_projets.repository.UtilisateurRepository;

@Service
public class AccesProvisoireService {
    private final UtilisateurService comptes;
    private final UtilisateurRepository utilisateurs;
    private final PasswordEncoder encoder;
    private final CourrielAccesService courriels;
    private final Clock horloge;
    private final long duree;
    private final TransactionTemplate transaction;
    private final SecureRandom aleatoire = new SecureRandom();

    public AccesProvisoireService(UtilisateurService comptes, UtilisateurRepository utilisateurs,
            PasswordEncoder encoder, CourrielAccesService courriels, Clock horloge,
            PlatformTransactionManager manager, @Value("${LAG_ACCES_VALIDITE_HEURES:24}") long duree) {
        this.comptes=comptes; this.utilisateurs=utilisateurs; this.encoder=encoder;
        this.courriels=courriels; this.horloge=horloge; this.duree=duree;
        if (duree < 1 || duree > 168) throw new IllegalArgumentException("La validité doit être comprise entre 1 et 168 heures.");
        transaction=new TransactionTemplate(manager);
        // Le courriel doit partir après le COMMIT, même si un appelant possède déjà une transaction.
        transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }
    public Resultat creer(CreationUtilisateurRequest demande) {
        String secret = generer();
        Utilisateur u = transaction.execute(tx -> {
            Utilisateur nouveau=comptes.creerUtilisateur(demande.nom(), demande.prenom(), demande.courriel(),
                secret, demande.codeRole(), demande.estActif());
            preparer(nouveau, secret);
            return utilisateurs.saveAndFlush(nouveau);
        });
        return envoyer(u, secret);
    }
    public Resultat renouveler(Integer id, String confirmationCourriel) {
        String secret=generer();
        Utilisateur u=transaction.execute(tx -> {
            Utilisateur compte=utilisateurs.findByIdPourModification(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Compte introuvable."));
            if (confirmationCourriel == null || !compte.getCourriel().equalsIgnoreCase(confirmationCourriel.trim()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Recopiez le courriel du compte pour confirmer la réinitialisation.");
            if (!Boolean.TRUE.equals(compte.getEstActif()))
                throw new ResponseStatusException(HttpStatus.CONFLICT,"Activez le compte avant de renouveler ses accès.");
            preparer(compte,secret);
            return utilisateurs.saveAndFlush(compte);
        });
        return envoyer(u,secret);
    }
    private void preparer(Utilisateur u,String secret) {
        u.setMotDePasseHash(encoder.encode(secret));
        u.setChangementMotDePasseRequis(true); u.setAccesProvisoireConsomme(false);
        u.setAccesProvisoireExpireLe(LocalDateTime.now(horloge).plusHours(duree));
        u.setVersionAcces(u.getVersionAcces()+1); u.setStatutCourriel("ENVOI_EN_COURS");
    }
    private String generer() { byte[] b=new byte[18]; aleatoire.nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    private Resultat envoyer(Utilisateur u,String secret) {
        String statut="ENVOYE";
        try { courriels.envoyer(u.getCourriel(),u.getPrenom(),u.getRole().getCodeRole(),secret,u.getAccesProvisoireExpireLe()); }
        catch (MailException e) { statut="ECHEC"; } // Ne jamais journaliser le message contenant les accès.
        String resultat=statut;
        Integer miseAJour=transaction.execute(tx -> utilisateurs.marquerCourriel(u.getIdUtilisateur(),u.getVersionAcces(),resultat));
        if (miseAJour == null || miseAJour == 0) return new Resultat(u.getIdUtilisateur(),"REMPLACE",
            "Compte enregistré. Ces accès ont été remplacés par une autre opération. Actualisez la liste.");
        return new Resultat(u.getIdUtilisateur(),statut, "ENVOYE".equals(statut)
            ? "Compte enregistré. Courriel d'accès accepté par Gmail."
            : "Compte enregistré, mais le courriel n'a pas pu être envoyé. Vérifiez Gmail puis utilisez Renvoyer les accès.");
    }
    public record Resultat(Integer idUtilisateur,String statutCourriel,String message) {}
}
