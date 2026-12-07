package com.lag.gestion_projets;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lag.gestion_projets.dto.*;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
  properties = {
    "spring.datasource.url=jdbc:h2:mem:commentaires_api;DB_CLOSE_DELAY=-1",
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
@Import(CommentaireApiTest.ConfigurationHorloge.class)
class CommentaireApiTest {

  @Autowired
  MockMvc mvc;

  @Autowired
  ObjectMapper json;

  @Autowired
  ProjetRepository projets;

  @Autowired
  TacheRepository taches;

  @Autowired
  UtilisateurRepository utilisateurs;

  @Autowired
  RoleRepository roles;

  @Autowired
  AffectationTacheRepository affectations;

  @Autowired
  CommentaireRepository messages;

  @Autowired
  CommentaireService service;

  @Autowired
  UtilisateurService comptes;

  @Autowired
  SuppressionProjetService suppression;

  @Autowired
  ModeleService modeles;

  @Autowired
  JdbcTemplate jdbc;

  @Autowired
  HorlogeTest horloge;

  @TestConfiguration(proxyBeanMethods = false)
  static class ConfigurationHorloge {

    @Bean
    @Primary
    HorlogeTest horlogeCommentairesTest() {
      return new HorlogeTest();
    }
  }

  static final class HorlogeTest extends Clock {

    private Instant instantCourant = Instant.EPOCH;

    void regler(Instant instant) {
      this.instantCourant = instant;
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return Clock.fixed(instantCourant, zone);
    }

    @Override
    public Instant instant() {
      return instantCourant;
    }
  }

  Utilisateur employe, autreEmploye, manager, autreManager, admin;
  Projet projet;
  Tache tache, autreTache;
  final Instant depart = Instant.parse("2026-12-06T23:00:00Z");

  @BeforeEach
  void preparer() {
    horloge.regler(depart);
    jdbc.update("update commentaire set id_parent=null");
    messages.deleteAllInBatch();
    jdbc.update("delete from membre_equipe");
    jdbc.update("update equipe set id_equipe_parente=null");
    jdbc.update("delete from equipe");
    jdbc.update("delete from saisie_temps");
    jdbc.update("delete from feuille_temps");
    affectations.deleteAllInBatch();
    jdbc.update("update tache set id_tache_parente=null");
    taches.deleteAllInBatch();
    projets.deleteAllInBatch();
    utilisateurs.deleteAllInBatch();
    roles.deleteAllInBatch();
    var re = new Role();
    re.setCodeRole("EMPLOYE");
    roles.saveAndFlush(re);
    var rg = new Role();
    rg.setCodeRole("GESTIONNAIRE");
    roles.saveAndFlush(rg);
    var ra = new Role();
    ra.setCodeRole("ADMIN");
    roles.saveAndFlush(ra);
    employe = utilisateur("employe", re);
    autreEmploye = utilisateur("autreEmploye", re);
    manager = utilisateur("gestionnaire", rg);
    autreManager = utilisateur("autreManager", rg);
    admin = utilisateur("admin", ra);
    projet = new Projet();
    projet.setCodeProjet("PRJ-DISCUSSION");
    projet.setTitre("Discussion");
    projet.setStatutProjet("EN_ATTENTE");
    projet.setGestionnaire(manager);
    projets.saveAndFlush(projet);
    tache = tache("Tâche affectée");
    autreTache = tache("Autre tâche");
    affectations.saveAndFlush(
      new AffectationTache(tache.getIdTache(), employe.getIdUtilisateur())
    );
  }

  Utilisateur utilisateur(String nom, Role role) {
    var u = new Utilisateur();
    u.setPrenom(nom);
    u.setNom("Test");
    u.setCourriel(nom + "@test.ca");
    u.setRole(role);
    u.setMotDePasseHash("hash-test");
    return utilisateurs.saveAndFlush(u);
  }

  Tache tache(String nom) {
    var t = new Tache();
    t.setProjet(projet);
    t.setNomTache(nom);
    return taches.saveAndFlush(t);
  }

  String url() {
    return "/api/commentaires/taches/" + tache.getIdTache();
  }

  org.springframework.security.core.Authentication auth(Utilisateur u) {
    return new UsernamePasswordAuthenticationToken(
      u.getCourriel(),
      "",
      List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().getCodeRole()))
    );
  }

  String role(Utilisateur u) {
    return u.getRole().getCodeRole();
  }

  CommentaireDto.Message publier(Utilisateur u, Integer parent) {
    return service.creer(
      tache.getIdTache(),
      new CommentaireDto.Creation("Message de test", parent),
      auth(u)
    );
  }

  int statut(Runnable r) {
    return assertThrows(
      org.springframework.web.server.ResponseStatusException.class,
      r::run
    )
      .getStatusCode()
      .value();
  }

  @Test
  void employeAffectePeutPublierAuteurEtDateSontServeur() throws Exception {
    mvc
      .perform(
        post(url())
          .with(user(employe.getCourriel()).roles("EMPLOYE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"contenu\":\"Mon travail\",\"idAuteur\":999}")
      )
      .andExpect(status().isCreated())
      .andExpect(jsonPath("idAuteur").value(employe.getIdUtilisateur()))
      .andExpect(jsonPath("datePublication").value("2026-12-06T23:00:00Z"));
  }

  @Test
  void employeNonAffecteNeLitPasEtNePubliePas() {
    assertEquals(
      404,
      statut(() -> service.lister(tache.getIdTache(), auth(autreEmploye)))
    );
    assertEquals(404, statut(() -> publier(autreEmploye, null)));
  }

  @Test
  void gestionnaireAutreProjetLectureSeule() {
    publier(employe, null);
    assertEquals(
      1,
      service
        .lister(tache.getIdTache(), auth(autreManager))
        .commentaires()
        .size()
    );
    assertFalse(
      service.lister(tache.getIdTache(), auth(autreManager)).peutCommenter()
    );
    assertEquals(403, statut(() -> publier(autreManager, null)));
  }

  @Test
  void gestionnaireResponsablePeutRepondre() {
    var c = publier(employe, null);
    var reponse = publier(manager, c.idCommentaire());
    assertEquals(c.idCommentaire(), reponse.idParent());
    assertEquals(
      2,
      service.lister(tache.getIdTache(), auth(employe)).commentaires().size()
    );
  }

  @Test
  void adminPeutPublierMaisPasCorrigerAutrui() {
    var c = publier(employe, null);
    publier(admin, c.idCommentaire());
    assertEquals(
      403,
      statut(() ->
        service.modifier(
          tache.getIdTache(),
          c.idCommentaire(),
          new CommentaireDto.Modification("Interdit"),
          auth(admin)
        )
      )
    );
  }

  @Test
  void autreAuteurNeSupprimePas() {
    var c = publier(employe, null);
    assertEquals(
      403,
      statut(() ->
        service.supprimer(tache.getIdTache(), c.idCommentaire(), auth(manager))
      )
    );
    assertTrue(messages.existsById(c.idCommentaire()));
  }

  @Test
  void correctionAvantVingtMinutesPorteMentionModifie() {
    var c = publier(employe, null);
    horloge.regler(depart.plusSeconds(1199));
    var m = service.modifier(
      tache.getIdTache(),
      c.idCommentaire(),
      new CommentaireDto.Modification("Corrigé"),
      auth(employe)
    );
    assertNotNull(m.dateModification());
    assertEquals("Corrigé", m.contenu());
    assertEquals(c.datePublication(), m.datePublication());
    assertEquals(c.limiteModification(), m.limiteModification());
  }

  @Test
  void exactementVingtMinutesRefuseCorrectionEtSuppression() {
    var c = publier(employe, null);
    horloge.regler(depart.plusSeconds(1200));
    assertFalse(
      service
        .lister(tache.getIdTache(), auth(employe))
        .commentaires()
        .getFirst()
        .modifiable()
    );
    assertEquals(
      409,
      statut(() ->
        service.modifier(
          tache.getIdTache(),
          c.idCommentaire(),
          new CommentaireDto.Modification("Trop tard"),
          auth(employe)
        )
      )
    );
    assertEquals(
      409,
      statut(() ->
        service.supprimer(tache.getIdTache(), c.idCommentaire(), auth(employe))
      )
    );
  }

  @Test
  void modificationNeRelancePasDelai() {
    var c = publier(employe, null);
    horloge.regler(depart.plusSeconds(900));
    service.modifier(
      tache.getIdTache(),
      c.idCommentaire(),
      new CommentaireDto.Modification("Correction"),
      auth(employe)
    );
    horloge.regler(depart.plusSeconds(1201));
    assertEquals(
      409,
      statut(() ->
        service.supprimer(tache.getIdTache(), c.idCommentaire(), auth(employe))
      )
    );
  }

  @Test
  void reponseVerrouilleImmediatementLeParent() {
    var c = publier(employe, null);
    publier(manager, c.idCommentaire());
    assertEquals(
      409,
      statut(() ->
        service.modifier(
          tache.getIdTache(),
          c.idCommentaire(),
          new CommentaireDto.Modification("Refus"),
          auth(employe)
        )
      )
    );
    assertEquals(
      409,
      statut(() ->
        service.supprimer(tache.getIdTache(), c.idCommentaire(), auth(employe))
      )
    );
  }

  @Test
  void retirerReponseNeDeverrouillePasHistoriqueDuParent() {
    var c = publier(employe, null);
    var r = publier(manager, c.idCommentaire());
    service.supprimer(tache.getIdTache(), r.idCommentaire(), auth(manager));
    assertEquals(
      409,
      statut(() ->
        service.supprimer(tache.getIdTache(), c.idCommentaire(), auth(employe))
      )
    );
  }

  @Test
  void suppressionRecenteSansReponse() {
    var c = publier(employe, null);
    service.supprimer(tache.getIdTache(), c.idCommentaire(), auth(employe));
    assertEquals(0, messages.count());
  }

  @Test
  void parentAutreTacheRefuseSansPublication() {
    var c = publier(manager, null);
    assertEquals(
      404,
      statut(() ->
        service.creer(
          autreTache.getIdTache(),
          new CommentaireDto.Creation("Refus", c.idCommentaire()),
          auth(manager)
        )
      )
    );
    assertEquals(1, messages.count());
  }

  @Test
  void modificationParMauvaiseTacheIntrouvable() {
    var c = publier(manager, null);
    assertEquals(
      404,
      statut(() ->
        service.modifier(
          autreTache.getIdTache(),
          c.idCommentaire(),
          new CommentaireDto.Modification("Refus"),
          auth(manager)
        )
      )
    );
  }

  @Test
  void modelePasDeDiscussion() {
    projet.setEstTemplate(true);
    projets.saveAndFlush(projet);
    assertEquals(404, statut(() -> publier(manager, null)));
  }

  @Test
  void compteDesactiveRefuse() {
    employe.setEstActif(false);
    utilisateurs.saveAndFlush(employe);
    assertEquals(403, statut(() -> publier(employe, null)));
  }

  @Test
  void rolePerimeRefuse() {
    var a = auth(employe);
    employe.setRole(manager.getRole());
    utilisateurs.saveAndFlush(employe);
    assertEquals(403, statut(() -> service.lister(tache.getIdTache(), a)));
  }

  @Test
  void retraitAffectationRetireAccesSansSupprimerDiscussion() {
    publier(employe, null);
    affectations.deleteAllInBatch();
    assertEquals(
      404,
      statut(() -> service.lister(tache.getIdTache(), auth(employe)))
    );
    assertEquals(
      1,
      service.lister(tache.getIdTache(), auth(manager)).commentaires().size()
    );
  }

  @Test
  void auteurAvecCommentaireProtegeSuppressionCompte() {
    publier(employe, null);
    affectations.deleteAllInBatch();
    assertEquals(
      409,
      statut(() ->
        comptes.supprimerUtilisateur(
          employe.getIdUtilisateur(),
          employe.getCourriel(),
          admin.getCourriel()
        )
      )
    );
    assertEquals(1, messages.count());
  }

  @Test
  void commentaireEtNoteDeTempsDistincts() {
    publier(employe, null);
    assertEquals(
      0,
      jdbc.queryForObject("select count(*) from saisie_temps", Integer.class)
    );
    assertEquals(
      0,
      jdbc.queryForObject("select count(*) from feuille_temps", Integer.class)
    );
  }

  @Test
  void projetSuppressionInclutDiscussionEtReponses() {
    var c = publier(employe, null);
    publier(manager, c.idCommentaire());
    var a = suppression.preparer(projet.getIdProjet(), auth(manager));
    assertEquals(2, a.nombreCommentaires());
    suppression.supprimer(
      projet.getIdProjet(),
      new SuppressionProjetDto.Demande(a.codeProjet(), a.empreinte()),
      auth(manager)
    );
    assertEquals(0, messages.count());
    assertFalse(projets.existsById(projet.getIdProjet()));
  }

  @Test
  void nouveauCommentaireInvalideApercuSuppression() {
    var a = suppression.preparer(projet.getIdProjet(), auth(manager));
    publier(employe, null);
    assertEquals(
      409,
      statut(() ->
        suppression.supprimer(
          projet.getIdProjet(),
          new SuppressionProjetDto.Demande(a.codeProjet(), a.empreinte()),
          auth(manager)
        )
      )
    );
    assertTrue(projets.existsById(projet.getIdProjet()));
  }

  @Test
  void correctionCommentaireInvalideApercuSuppression() {
    var c = publier(employe, null);
    var a = suppression.preparer(projet.getIdProjet(), auth(manager));
    service.modifier(
      tache.getIdTache(),
      c.idCommentaire(),
      new CommentaireDto.Modification("Nouveau contenu"),
      auth(employe)
    );
    assertEquals(
      409,
      statut(() ->
        suppression.supprimer(
          projet.getIdProjet(),
          new SuppressionProjetDto.Demande(a.codeProjet(), a.empreinte()),
          auth(manager)
        )
      )
    );
  }

  @Test
  void modeleEtCopieSansDiscussion() {
    publier(employe, null);
    var m = modeles.creer(
      new ModeleDto.Creation(projet.getIdProjet(), "Modèle test"),
      auth(manager)
    );
    var copie = modeles.dupliquer(
      m.modele().idModele(),
      new ProjetDto.Enregistrement(
        null,
        "Copie",
        "",
        java.math.BigDecimal.ZERO,
        LocalDate.of(2026, 12, 7),
        LocalDate.of(2026, 12, 9),
        "EN_ATTENTE",
        null
      ),
      auth(manager)
    );
    assertEquals(1, messages.count());
    assertTrue(
      taches
        .findByProjet_IdProjetOrderByIdTacheAsc(copie.idProjet())
        .stream()
        .allMatch(t -> messages.lister(t.getIdTache()).isEmpty())
    );
  }

  @Test
  void requeteSansCsrfRefusee() throws Exception {
    mvc
      .perform(
        post(url())
          .with(user(employe.getCourriel()).roles("EMPLOYE"))
          .contentType("application/json")
          .content("{\"contenu\":\"Refus\"}")
      )
      .andExpect(status().isForbidden());
  }

  @Test
  void contenuVideRefuse() throws Exception {
    mvc
      .perform(
        post(url())
          .with(user(employe.getCourriel()).roles("EMPLOYE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"contenu\":\"   \"}")
      )
      .andExpect(status().isBadRequest());
  }

  @Test
  void contenuTropLongRefuse() throws Exception {
    mvc
      .perform(
        post(url())
          .with(user(employe.getCourriel()).roles("EMPLOYE"))
          .with(csrf())
          .contentType("application/json")
          .content(json.writeValueAsString(Map.of("contenu", "x".repeat(4001))))
      )
      .andExpect(status().isBadRequest());
  }

  @Test
  void anonymeRedirigeVersConnexion() throws Exception {
    mvc.perform(get(url())).andExpect(status().is3xxRedirection());
  }

  @Test
  void apiPutEtDeleteDuProprietaire() throws Exception {
    var c = publier(employe, null);
    mvc
      .perform(
        put(url() + "/" + c.idCommentaire())
          .with(user(employe.getCourriel()).roles("EMPLOYE"))
          .with(csrf())
          .contentType("application/json")
          .content("{\"contenu\":\"Corrigé\"}")
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("dateModification").exists());
    mvc
      .perform(
        delete(url() + "/" + c.idCommentaire())
          .with(user(employe.getCourriel()).roles("EMPLOYE"))
          .with(csrf())
      )
      .andExpect(status().isNoContent());
  }

  @Test
  void apiGetRetourneDroitsEtListe() throws Exception {
    publier(employe, null);
    mvc
      .perform(
        get(url()).with(user(autreManager.getCourriel()).roles("GESTIONNAIRE"))
      )
      .andExpect(status().isOk())
      .andExpect(jsonPath("peutCommenter").value(false))
      .andExpect(jsonPath("commentaires[0].contenu").value("Message de test"));
  }

  @Test
  void heuresApprouveesProtegentAussiCommentaires() {
    publier(employe, null);
    jdbc.update(
      "insert into feuille_temps(id_employe,id_projet,semaine_debut,statut_feuille) values(?,?,?,'APPROUVEE')",
      employe.getIdUtilisateur(),
      projet.getIdProjet(),
      java.sql.Date.valueOf("2026-12-07")
    );
    var a = suppression.preparer(projet.getIdProjet(), auth(manager));
    assertFalse(a.possible());
    assertEquals(
      409,
      statut(() ->
        suppression.supprimer(
          projet.getIdProjet(),
          new SuppressionProjetDto.Demande(a.codeProjet(), a.empreinte()),
          auth(manager)
        )
      )
    );
    assertEquals(1, messages.count());
  }

  @Test
  void tacheTermineeAccepteUneDiscussionMaisPasUneSaisie() {
    tache.setStatutTache("TERMINEE");
    taches.saveAndFlush(tache);
    publier(employe, null);
    assertEquals(1, messages.count());
    assertEquals(
      0,
      jdbc.queryForObject("select count(*) from saisie_temps", Integer.class)
    );
  }

  @Test
  void reponseAUneReponseResteDansMemeTache() {
    var c = publier(employe, null);
    var a = publier(manager, c.idCommentaire());
    var b = publier(employe, a.idCommentaire());
    assertEquals(a.idCommentaire(), b.idParent());
    assertEquals(
      3,
      service.lister(tache.getIdTache(), auth(employe)).commentaires().size()
    );
  }
}
