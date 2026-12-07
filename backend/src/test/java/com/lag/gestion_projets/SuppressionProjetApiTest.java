package com.lag.gestion_projets;

import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.ModeleService;
import com.lag.gestion_projets.service.SuppressionProjetService;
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

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:suppression_api;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=create-drop",
    "LAG_GMAIL_ADRESSE=","LAG_GMAIL_MOT_DE_PASSE_APPLICATION="})
@AutoConfigureMockMvc
class SuppressionProjetApiTest {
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
        source=new Projet();source.setStatutProjet("EN_ATTENTE");source.setTitre("Projet source");source.setCodeProjet("PRJ-HTTP");source.setGestionnaire(manager);projets.saveAndFlush(source);
        Tache t=new Tache();t.setProjet(source);t.setNomTache("Tâche test");taches.saveAndFlush(t);
        idModele=service.creer(new ModeleDto.Creation(source.getIdProjet(),"Modèle HTTP"),new UsernamePasswordAuthenticationToken("gestionnaire@lag.ca","",List.of())).modele().idModele();
    }
    String demande(String utilisateur,String role) throws Exception {
        var r=mvc.perform(get("/api/projets/"+source.getIdProjet()+"/suppression").with(user(utilisateur).roles(role))).andExpect(status().isOk()).andReturn();
        String empreinte=new com.fasterxml.jackson.databind.ObjectMapper().readTree(r.getResponse().getContentAsString()).get("empreinte").asText();
        return "{\"confirmationCode\":\""+source.getCodeProjet()+"\",\"empreinte\":\""+empreinte+"\"}";
    }
    @Test void apercuAnnonceLesDonneesASupprimer() throws Exception {
        mvc.perform(get("/api/projets/"+source.getIdProjet()+"/suppression").with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.possible").value(true)).andExpect(jsonPath("$.nombreTaches").value(1))
            .andExpect(jsonPath("$.codeProjet").value(source.getCodeProjet())).andExpect(jsonPath("$.empreinte").isString());
    }
    @Test void gestionnaireResponsableSupprimeAvecConfirmationEtCsrf() throws Exception {
        String d=demande("gestionnaire@lag.ca","GESTIONNAIRE");
        mvc.perform(delete("/api/projets/"+source.getIdProjet()).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content(d)).andExpect(status().isNoContent());
        assertFalse(projets.existsById(source.getIdProjet()));assertTrue(projets.existsById(idModele));
    }
    @Test void administrateurSuitLesMemesRegles() throws Exception {
        String d=demande("admin@lag.ca","ADMIN");
        mvc.perform(delete("/api/projets/"+source.getIdProjet()).with(user("admin@lag.ca").roles("ADMIN")).with(csrf()).contentType("application/json").content(d)).andExpect(status().isNoContent());
    }
    @Test void autreGestionnaireRefuseMemeParUrlDirecte() throws Exception {
        String d=demande("gestionnaire@lag.ca","GESTIONNAIRE");
        mvc.perform(get("/api/projets/"+source.getIdProjet()+"/suppression").with(user("autre@lag.ca").roles("GESTIONNAIRE"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/projets/"+source.getIdProjet()).with(user("autre@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content(d)).andExpect(status().isForbidden());assertTrue(projets.existsById(source.getIdProjet()));
    }
    @Test void employeRefuse() throws Exception {
        mvc.perform(get("/api/projets/"+source.getIdProjet()+"/suppression").with(user("employe@lag.ca").roles("EMPLOYE"))).andExpect(status().isForbidden());
    }
    @Test void suppressionSansCsrfRefusee() throws Exception {
        String d=demande("gestionnaire@lag.ca","GESTIONNAIRE");mvc.perform(delete("/api/projets/"+source.getIdProjet()).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).contentType("application/json").content(d)).andExpect(status().isForbidden());assertTrue(projets.existsById(source.getIdProjet()));
    }
    @Test void suppressionSansConfirmationRefusee() throws Exception {
        mvc.perform(delete("/api/projets/"+source.getIdProjet()).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content("{}")).andExpect(status().isBadRequest());assertTrue(projets.existsById(source.getIdProjet()));
    }
    @Test void projetActifRefusePourAdministrateur() throws Exception {
        source.setStatutProjet("ACTIF");projets.saveAndFlush(source);String d=demande("admin@lag.ca","ADMIN");
        mvc.perform(delete("/api/projets/"+source.getIdProjet()).with(user("admin@lag.ca").roles("ADMIN")).with(csrf()).contentType("application/json").content(d)).andExpect(status().isConflict());assertTrue(projets.existsById(source.getIdProjet()));
    }
    @Test void changementEntreApercuEtConfirmationRetourneConflit() throws Exception {
        String d=demande("gestionnaire@lag.ca","GESTIONNAIRE");source.setTitre("Nom modifié");projets.saveAndFlush(source);
        mvc.perform(delete("/api/projets/"+source.getIdProjet()).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content(d)).andExpect(status().isConflict());assertTrue(projets.existsById(source.getIdProjet()));
    }
    @Test void modeleNePeutPasEtreSupprimeParCetteRoute() throws Exception {
        String d=demande("gestionnaire@lag.ca","GESTIONNAIRE");
        mvc.perform(delete("/api/projets/"+idModele).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE")).with(csrf()).contentType("application/json").content(d)).andExpect(status().isNotFound());assertTrue(projets.existsById(idModele));
    }
    @Test void clientNonConnecteNeRecoitPasApercu() throws Exception {mvc.perform(get("/api/projets/"+source.getIdProjet()+"/suppression")).andExpect(status().is3xxRedirection());}
}
