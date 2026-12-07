package com.lag.gestion_projets.service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class CourrielAccesService {
    private final JavaMailSender mail;
    private final String expediteur, url;
    public CourrielAccesService(JavaMailSender mail,
            @Value("${LAG_GMAIL_ADRESSE:}") String expediteur,
            @Value("${LAG_URL_APPLICATION:http://localhost:8080}") String url) {
        this.mail = mail; this.expediteur = expediteur; this.url = url.replaceAll("/+$", "");
        java.net.URI uri = java.net.URI.create(this.url);
        if (!("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) || uri.getHost() == null)
            throw new IllegalArgumentException("LAG_URL_APPLICATION doit être une adresse HTTP ou HTTPS valide.");
    }
    public void envoyer(String destinataire, String prenom, String role, String provisoire, LocalDateTime expiration) {
        if (expediteur.isBlank()) throw new MailSendException("Configuration Gmail absente.");
        String espace = switch(role) { case "ADMIN" -> "admin"; case "GESTIONNAIRE" -> "gestionnaire"; default -> "employe"; };
        String date = expiration.atZone(ZoneOffset.UTC).withZoneSameInstant(ZoneId.of("America/Toronto"))
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm z"));
        SimpleMailMessage m = new SimpleMailMessage();
        m.setFrom(expediteur); m.setTo(destinataire); m.setSubject("Vos accès à LAG Projets");
        m.setText("Bonjour " + prenom + ",\n\nVoici vos nouveaux accès à LAG Projets.\n"
            + "Connexion : " + url + "/" + espace + "/connexion.html\n"
            + "Identifiant : " + destinataire + "\nMot de passe provisoire : " + provisoire
            + "\nValable jusqu'au " + date + ".\n\n"
            + "Ce mot de passe permet une seule connexion. Vous devrez ensuite choisir votre mot de passe personnel avant d'accéder à l'application."
            + "\nSi vous quittez cette étape, demandez à votre administrateur de renouveler vos accès."
            + "\nVotre mot de passe personnel ne sera jamais envoyé par courriel.\n\nL'équipe LAG Projets");
        mail.send(m);
    }
}
