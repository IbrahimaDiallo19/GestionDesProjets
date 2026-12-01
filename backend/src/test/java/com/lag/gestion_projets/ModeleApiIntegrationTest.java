package com.lag.gestion_projets;

import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.ModeleService;
import com.lag.gestion_projets.dto.ModeleDto;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:modeles_api;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=create-drop",
    "LAG_GMAIL_ADRESSE=","LAG_GMAIL_MOT_DE_PASSE_APPLICATION="})
@AutoConfigureMockMvc
class ModeleApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ProjetRepository projets;
    @Autowired TacheRepository taches;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired RoleRepository roles;
    @Autowired ModeleService service;
    @Autowired JdbcTemplate jdbc;
    Projet source; Integer idModele;
    @BeforeEach void preparer() {
        jdbc.update("delete from saisie_temps");jdbc.update("delete from feuille_temps");jdbc.update("delete from affectation_tache");
        jdbc.update("update tache set id_tache_parente=null");taches.deleteAllInBatch();projets.deleteAllInBatch();utilisateurs.deleteAllInBatch();roles.deleteAllInBatch();
        Utilisateur manager=null;
        for (String code:List.of("ADMIN","GESTIONNAIRE","EMPLOYE")) {
            Role r=new Role();r.setCodeRole(code);roles.saveAndFlush(r);
            Utilisateur u=new Utilisateur();u.setNom("Test");u.setPrenom("Compte");u.setCourriel(code.toLowerCase()+"@lag.ca");u.setRole(r);u.setMotDePasseHash("hash-test");utilisateurs.saveAndFlush(u);
            if(code.equals("GESTIONNAIRE"))manager=u;
        }
        Utilisateur autre=new Utilisateur();autre.setNom("Autre");autre.setPrenom("Manager");autre.setCourriel("autre@lag.ca");autre.setRole(manager.getRole());autre.setMotDePasseHash("hash-test");utilisateurs.saveAndFlush(autre);
        source=new Projet();source.setTitre("Projet source");source.setCodeProjet("PRJ-HTTP");source.setGestionnaire(manager);projets.saveAndFlush(source);
        Tache t=new Tache();t.setProjet(source);t.setNomTache("Tâche test");taches.saveAndFlush(t);
        idModele=service.creer(new ModeleDto.Creation(source.getIdProjet(),"Modèle HTTP"),new UsernamePasswordAuthenticationToken("gestionnaire@lag.ca","",List.of())).modele().idModele();
    }
    @Test void employeNePeutPasConsulterLesModelesMemeParUrlDirecte() throws Exception {
        mvc.perform(get("/api/modeles/"+idModele).with(user("employe@lag.ca").roles("EMPLOYE"))).andExpect(status().isForbidden());
    }
    @Test void sessionAbsenteNeRecoitAucuneDonnee() throws Exception { mvc.perform(get("/api/modeles")).andExpect(status().is3xxRedirection()); }
    @Test void creationExigeCsrfEtRetourneStructureSansDonneesDeTravail() throws Exception {
        String json="{\"idProjet\":"+source.getIdProjet()+",\"nom\":\"Modèle HTTP 2\"}";
        mvc.perform(post("/api/modeles").with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).contentType("application/json").content(json)).andExpect(status().isForbidden());
        mvc.perform(post("/api/modeles").with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content(json))
            .andExpect(status().isCreated()).andExpect(header().exists("Location")).andExpect(jsonPath("$.taches[0].nomTache").value("Tâche test"))
            .andExpect(jsonPath("$.taches[0].description").doesNotExist());
    }
    @Test void autreGestionnaireConsulteMaisNeSupprimePas() throws Exception {
        mvc.perform(get("/api/modeles/"+idModele).with(user("autre@lag.ca").roles("GESTIONNAIRE"))).andExpect(status().isOk()).andExpect(jsonPath("$.modele.supprimable").value(false));
        mvc.perform(delete("/api/modeles/"+idModele).with(user("autre@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content("{\"confirmationNom\":\"Modèle HTTP\"}"))
            .andExpect(status().isForbidden());assertTrue(projets.existsById(idModele));
    }
    @Test void suppressionExigeNomExactEtCsrf() throws Exception {
        mvc.perform(delete("/api/modeles/"+idModele).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content("{\"confirmationNom\":\"incorrect\"}"))
            .andExpect(status().isBadRequest());assertTrue(projets.existsById(idModele));
        mvc.perform(delete("/api/modeles/"+idModele).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).contentType("application/json").content("{\"confirmationNom\":\"Modèle HTTP\"}"))
            .andExpect(status().isForbidden());assertTrue(projets.existsById(idModele));
    }
    @Test void administrateurSupprimeAvecConfirmation() throws Exception {
        mvc.perform(delete("/api/modeles/"+idModele).with(user("admin@lag.ca").roles("ADMIN")).with(csrf()).contentType("application/json").content("{\"confirmationNom\":\"Modèle HTTP\"}"))
            .andExpect(status().isNoContent());assertFalse(projets.existsById(idModele));
    }
    @Test void dupliquerCreeProjetAvecNouveauCodeEtResponsableConnecte() throws Exception {
        String json="{\"titre\":\"Nouveau\",\"heuresEstimeesTotales\":12,\"dateDebut\":\"2026-12-02\",\"dateEcheance\":\"2026-12-10\",\"statutProjet\":\"EN_ATTENTE\"}";
        var resultat=mvc.perform(post("/api/modeles/"+idModele+"/projets").with(user("autre@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content(json))
            .andExpect(status().isCreated()).andExpect(header().exists("Location"))
            .andExpect(jsonPath("$.idGestionnaire").value(utilisateurs.findByCourriel("autre@lag.ca").orElseThrow().getIdUtilisateur())).andReturn();
        assertTrue(resultat.getResponse().getContentAsString().contains("PRJ-"));assertTrue(projets.existsById(idModele));
    }
    @Test void impossibleDeModifierUnModeleViaLesRoutesDesProjets() throws Exception {
        mvc.perform(put("/api/projets/"+idModele).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content("{}"))
            .andExpect(status().isNotFound());
    }
    @Test void adminDisposeDunePageModeles() throws Exception {
        mvc.perform(get("/admin/modeles.html").with(user("admin@lag.ca").roles("ADMIN"))).andExpect(status().isOk());
    }
    @Test void compteAvecMotDePasseProvisoireNeContournePasLeChangement() throws Exception {
        Utilisateur u=utilisateurs.findByCourriel("gestionnaire@lag.ca").orElseThrow();u.setVersionAcces(1);u.setChangementMotDePasseRequis(true);u.setAccesProvisoireConsomme(true);u.setAccesProvisoireExpireLe(java.time.LocalDateTime.now(java.time.Clock.systemUTC()).plusHours(1));utilisateurs.saveAndFlush(u);
        var session=new MockHttpSession();session.setAttribute("LAG_VERSION_ACCES",1L);session.setAttribute("LAG_ID_UTILISATEUR",u.getIdUtilisateur());
        mvc.perform(get("/api/modeles").session(session).with(user(u.getCourriel()).roles("GESTIONNAIRE"))).andExpect(status().isForbidden());
    }
}
