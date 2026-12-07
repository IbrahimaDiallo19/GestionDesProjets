package com.lag.gestion_projets;

import com.lag.gestion_projets.entity.Role;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.CourrielAccesService;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={
    "spring.datasource.url=jdbc:h2:mem:parcours;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect", "spring.jpa.hibernate.ddl-auto=create-drop",
    "LAG_GMAIL_ADRESSE=", "LAG_GMAIL_MOT_DE_PASSE_APPLICATION="
})
@AutoConfigureMockMvc
class ParcoursAccesIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired RoleRepository roles;
    @Autowired PasswordEncoder encoder;
    @MockitoBean CourrielAccesService courriels;
    MockHttpSession connexion(String email,String motDePasse,String espace,String destination) throws Exception {
        return (MockHttpSession)mvc.perform(post("/connexion").with(csrf()).param("courriel",email)
            .param("motDePasse",motDePasse).param("espace",espace))
            .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl(destination))
            .andReturn().getRequest().getSession(false);
    }
    @Test void creationConnexionChangementPuisReinitialisationAdmin() throws Exception {
        Role admin=new Role();admin.setCodeRole("ADMIN");roles.saveAndFlush(admin);
        Role employe=new Role();employe.setCodeRole("EMPLOYE");roles.saveAndFlush(employe);
        Utilisateur administrateur=new Utilisateur();administrateur.setNom("Admin");administrateur.setPrenom("Test");
        administrateur.setCourriel("admin-parcours@lag.ca");administrateur.setRole(admin);
        administrateur.setMotDePasseHash(encoder.encode("Admin-existant-12345"));utilisateurs.saveAndFlush(administrateur);
        MockHttpSession sessionAdmin=connexion("admin-parcours@lag.ca","Admin-existant-12345","admin","/admin/tableau-de-bord.html");
        AtomicReference<String> secret=new AtomicReference<>();
        doAnswer(a->{secret.set(a.getArgument(3));return null;}).when(courriels).envoyer(anyString(),anyString(),anyString(),anyString(),any());
        String payload="{\"nom\":\"Diallo\",\"prenom\":\"Test\",\"courriel\":\"test-parcours@lag.ca\",\"codeRole\":\"EMPLOYE\",\"estActif\":true}";
        mvc.perform(post("/api/utilisateurs").session(sessionAdmin).contentType("application/json").content(payload)).andExpect(status().isForbidden());
        mvc.perform(post("/api/utilisateurs").session(sessionAdmin).with(csrf()).contentType("application/json").content(payload))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.statutCourriel").value("ENVOYE"))
            .andExpect(jsonPath("$.motDePasse").doesNotExist());
        String premier=secret.get();assertNotNull(premier);
        MockHttpSession limitee=connexion("test-parcours@lag.ca",premier,"employe","/changer-mot-de-passe.html");
        mvc.perform(get("/employe/mes-taches.html").session(limitee)).andExpect(redirectedUrl("/changer-mot-de-passe.html"));
        mvc.perform(get("/api/mes-taches").session(limitee)).andExpect(status().isForbidden());
        connexion("test-parcours@lag.ca",premier,"employe","/employe/connexion.html?error");
        mvc.perform(post("/api/mot-de-passe").session(limitee).contentType("application/json")
            .content("{\"nouveauMotDePasse\":\"Personnel-test-123456\",\"confirmation\":\"Personnel-test-123456\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/mot-de-passe").session(limitee).with(csrf()).contentType("application/json")
            .content("{\"nouveauMotDePasse\":\"Personnel-test-123456\",\"confirmation\":\"Personnel-test-123456\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.destination").value("/employe/mes-taches.html"));
        mvc.perform(get("/api/moi").session(limitee)).andExpect(status().isOk());
        MockHttpSession personnelle=connexion("test-parcours@lag.ca","Personnel-test-123456","employe","/employe/mes-taches.html");
        Integer id=utilisateurs.findByCourriel("test-parcours@lag.ca").orElseThrow().getIdUtilisateur();
        String reinitialisation="{\"confirmationCourriel\":\"test-parcours@lag.ca\"}";
        mvc.perform(post("/api/utilisateurs/"+id+"/acces-provisoires").session(personnelle).with(csrf())
            .contentType("application/json").content(reinitialisation)).andExpect(status().isForbidden());
        mvc.perform(post("/api/utilisateurs/"+id+"/acces-provisoires").session(sessionAdmin).with(csrf())
            .contentType("application/json").content(reinitialisation))
            .andExpect(status().isOk()).andExpect(jsonPath("$.statutCourriel").value("ENVOYE"));
        mvc.perform(get("/api/moi").session(personnelle)).andExpect(status().isUnauthorized());
        connexion("test-parcours@lag.ca","Personnel-test-123456","employe","/employe/connexion.html?error");
        assertNotEquals(premier,secret.get());
        connexion("test-parcours@lag.ca",secret.get(),"employe","/changer-mot-de-passe.html");
    }
}
