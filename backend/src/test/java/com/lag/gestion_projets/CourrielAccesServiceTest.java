package com.lag.gestion_projets;

import com.lag.gestion_projets.service.CourrielAccesService;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CourrielAccesServiceTest {
    @Test void messageContientLienCompteEtExpiration() {
        var mail=mock(JavaMailSender.class,withSettings().mockMaker("mock-maker-subclass"));
        new CourrielAccesService(mail,"lag@gmail.com","http://localhost:8080/").envoyer("e@lag.ca","Joël","EMPLOYE","provisoire-test",LocalDateTime.of(2026,12,2,15,0));
        var capture=ArgumentCaptor.forClass(SimpleMailMessage.class); verify(mail).send(capture.capture());
        var m=capture.getValue(); assertArrayEquals(new String[]{"e@lag.ca"},m.getTo());
        assertEquals("lag@gmail.com",m.getFrom());assertTrue(m.getText().contains("/employe/connexion.html"));
        assertTrue(m.getText().contains("provisoire-test"));assertTrue(m.getText().contains("02/12/2026"));
        assertTrue(m.getText().contains("une seule connexion"));
    }
    @Test void absenceConfigurationNeSimulePasUnEnvoi() {
        var mail=mock(JavaMailSender.class,withSettings().mockMaker("mock-maker-subclass"));
        var service=new CourrielAccesService(mail,"","http://localhost:8080");
        assertThrows(MailException.class,()->service.envoyer("e@lag.ca","Joël","EMPLOYE","test",LocalDateTime.now())); verifyNoInteractions(mail);
    }
}
