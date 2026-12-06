package com.lag.gestion_projets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.lag.gestion_projets.dto.ModeleDto;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.ModeleService;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
  properties = {
    "spring.datasource.url=jdbc:h2:mem:equipes_api;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "LAG_GMAIL_ADRESSE=",
    "LAG_GMAIL_MOT_DE_PASSE_APPLICATION=",
  }
)
@AutoConfigureMockMvc
class EquipeApiTest {

  @Autowired
  MockMvc mvc;

  @Autowired
  ProjetRepository projets;

  @Autowired
  TacheRepository taches;

  @Autowired
  UtilisateurRepository utilisateurs;

  @Autowired
  RoleRepository roles;

  @Autowired
  ModeleService service;

  @Autowired
  com.lag.gestion_projets.service.EquipeService equipesService;

  @Autowired
  EquipeRepository equipes;

  @Autowired
  MembreEquipeRepository membres;

  @Autowired
  JdbcTemplate jdbc;

  Projet source;
  Integer idModele;

  @BeforeEach
  void preparer() {
    membres.deleteAllInBatch();
    jdbc.update("update equipe set id_equipe_parente=null");
    equipes.deleteAllInBatch();
    jdbc.update("delete from saisie_temps");
    jdbc.update("delete from feuille_temps");
    jdbc.update("delete from affectation_tache");
    jdbc.update("update tache set id_tache_parente=null");
    taches.deleteAllInBatch();
    projets.deleteAllInBatch();
    utilisateurs.deleteAllInBatch();
    roles.deleteAllInBatch();
    Utilisateur manager = null;
    for (String code : List.of("ADMIN", "GESTIONNAIRE", "EMPLOYE")) {
      Role r = new Role();
      r.setCodeRole(code);
      roles.saveAndFlush(r);
      Utilisateur u = new Utilisateur();
      u.setNom("Test");
      u.setPrenom("Compte");
      u.setCourriel(code.toLowerCase() + "@lag.ca");
      u.setRole(r);
      u.setMotDePasseHash("hash-test");
      utilisateurs.saveAndFlush(u);
      if (code.equals("GESTIONNAIRE")) manager = u;
    }
    Utilisateur autre = new Utilisateur();
    autre.setNom("Autre");
    autre.setPrenom("Manager");
    autre.setCourriel("autre@lag.ca");
    autre.setRole(manager.getRole());
    autre.setMotDePasseHash("hash-test");
    utilisateurs.saveAndFlush(autre);
    source = new Projet();
    source.setTitre("Projet source");
    source.setCodeProjet("PRJ-HTTP");
    source.setGestionnaire(manager);
    projets.saveAndFlush(source);
    Tache t = new Tache();
    t.setProjet(source);
    t.setNomTache("Tâche test");
    taches.saveAndFlush(t);
    idModele = service
      .creer(
        new ModeleDto.Creation(source.getIdProjet(), "Modèle HTTP"),
        new UsernamePasswordAuthenticationToken(
          "gestionnaire@lag.ca",
          "",
          List.of()
        )
      )
      .modele()
      .idModele();
  }

  String chemin() {
    return "/api/projets/" + source.getIdProjet() + "/equipes";
  }

  Integer creer() throws Exception {
    var r = mvc
      .perform(
        post(chemin())
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"nom\":\"Équipe HTTP\",\"idEquipeParente\":null}")
      )
      .andExpect(status().isCreated())
      .andExpect(header().exists("Location"))
      .andReturn();
    return new com.fasterxml.jackson.databind.ObjectMapper()
      .readTree(r.getResponse().getContentAsString())
      .get("idEquipe")
      .asInt();
  }

  @Test
  void creationPuisConsultationParUrlDeRessource() throws Exception {
    Integer id = creer();
    mvc
      .perform(
        get(chemin() + "/" + id).with(
          user("gestionnaire@lag.ca").roles("GESTIONNAIRE")
        )
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.nom").value("Équipe HTTP"));
    mvc
      .perform(
        get(chemin()).with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.equipes[0].niveau").value(1))
      .andExpect(jsonPath("$.projet.modifiable").value(true));
  }

  @Test
  void creationSansCsrfRefusee() throws Exception {
    mvc
      .perform(
        post(chemin())
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .contentType("application/json")
          .content("{\"nom\":\"A\"}")
      )
      .andExpect(status().isForbidden());
    assertEquals(0, equipes.count());
  }

  @Test
  void nomVideRefuse() throws Exception {
    mvc
      .perform(
        post(chemin())
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"nom\":\" \"}")
      )
      .andExpect(status().isBadRequest());
  }

  @Test
  void autreGestionnaireConsulteSansPouvoirEcrire() throws Exception {
    creer();
    mvc
      .perform(get(chemin()).with(user("autre@lag.ca").roles("GESTIONNAIRE")))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.projet.modifiable").value(false));
    mvc
      .perform(
        post(chemin())
          .with(user("autre@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"nom\":\"Interdit\"}")
      )
      .andExpect(status().isForbidden());
    assertEquals(1, equipes.count());
  }

  @Test
  void employeNePeutPasAccederAuxEquipesParAdresseDirecte() throws Exception {
    mvc
      .perform(get(chemin()).with(user("employe@lag.ca").roles("EMPLOYE")))
      .andExpect(status().isForbidden());
  }

  @Test
  void compteNonConnecteEstRedirige() throws Exception {
    mvc.perform(get(chemin())).andExpect(status().is3xxRedirection());
  }

  @Test
  void administrateurPeutCreerEquipe() throws Exception {
    mvc
      .perform(
        post(chemin())
          .with(user("admin@lag.ca").roles("ADMIN"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"nom\":\"Administration\"}")
      )
      .andExpect(status().isCreated());
  }

  @Test
  void ajoutEtRetraitMembrePassentParControleCsrf() throws Exception {
    Integer id = creer(),
      employe = utilisateurs
        .findByCourriel("employe@lag.ca")
        .orElseThrow()
        .getIdUtilisateur();
    String body = "{\"idEmploye\":" + employe + "}";
    mvc
      .perform(
        post(chemin() + "/" + id + "/membres")
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
          .contentType("application/json")
          .content(body)
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.membres[0].idEmploye").value(employe));
    mvc
      .perform(
        delete(chemin() + "/" + id + "/membres/" + employe).with(
          user("gestionnaire@lag.ca").roles("GESTIONNAIRE")
        )
      )
      .andExpect(status().isForbidden());
    assertEquals(1, membres.count());
    mvc
      .perform(
        delete(chemin() + "/" + id + "/membres/" + employe)
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
      )
      .andExpect(status().isNoContent());
    assertEquals(0, membres.count());
  }

  @Test
  void autoParentRefuseParServeur() throws Exception {
    Integer id = creer();
    mvc
      .perform(
        put(chemin() + "/" + id)
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"nom\":\"Cycle\",\"idEquipeParente\":" + id + "}")
      )
      .andExpect(status().isBadRequest());
  }

  @Test
  void suppressionExigeConfirmationExacte() throws Exception {
    Integer id = creer();
    mvc
      .perform(
        delete(chemin() + "/" + id)
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"confirmationNom\":\"incorrect\"}")
      )
      .andExpect(status().isBadRequest());
    assertTrue(equipes.existsById(id));
    mvc
      .perform(
        delete(chemin() + "/" + id)
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"confirmationNom\":\"Équipe HTTP\"}")
      )
      .andExpect(status().isNoContent());
    assertFalse(equipes.existsById(id));
  }

  @Test
  void pageAdministrationEquipesAccessible() throws Exception {
    mvc
      .perform(
        get("/admin/equipes.html").with(user("admin@lag.ca").roles("ADMIN"))
      )
      .andExpect(status().isOk());
  }

  @Test
  void modeleNePeutPasRecevoirEquipe() throws Exception {
    mvc
      .perform(
        post("/api/projets/" + idModele + "/equipes")
          .with(user("gestionnaire@lag.ca").roles("GESTIONNAIRE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"nom\":\"Interdit\"}")
      )
      .andExpect(status().isNotFound());
  }
}
