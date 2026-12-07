package com.lag.gestion_projets.config;

import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.mail.javamail.*;

@Configuration
public class CourrielConfig {
    @Bean public Clock horlogeAcces() { return Clock.systemUTC(); }

    @Bean public JavaMailSender expediteurGmail(
            @Value("${LAG_GMAIL_ADRESSE:}") String adresse,
            @Value("${LAG_GMAIL_MOT_DE_PASSE_APPLICATION:}") String secret) {
        JavaMailSenderImpl mail = new JavaMailSenderImpl();
        mail.setHost("smtp.gmail.com"); mail.setPort(587);
        mail.setUsername(adresse); mail.setPassword(secret.replace(" ", ""));
        mail.setDefaultEncoding("UTF-8");
        var p = mail.getJavaMailProperties();
        p.setProperty("mail.smtp.auth", "true");
        p.setProperty("mail.smtp.starttls.enable", "true");
        p.setProperty("mail.smtp.starttls.required", "true");
        p.setProperty("mail.smtp.ssl.checkserveridentity", "true");
        p.setProperty("mail.smtp.connectiontimeout", "5000");
        p.setProperty("mail.smtp.timeout", "5000");
        p.setProperty("mail.smtp.writetimeout", "5000");
        return mail;
    }
}
