package com.lag.gestion_projets;

import static org.junit.jupiter.api.Assertions.*;

import com.lag.gestion_projets.config.PasswordConfig;
import com.lag.gestion_projets.dto.*;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.entity.Role;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@DataJpaTest(
  showSql = false,
  properties = {
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
  }
)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
@Import(
  {
    EquipeService.class,
    ProjetService.class,
    ModeleService.class,
    SuppressionProjetService.class,
    UtilisateurService.class,
    PasswordConfig.class,
  }
)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class EquipeIntegrationTest {

  @Autowired
  EquipeService service;

  @Autowired
  ModeleService modeles;

  @Autowired
  SuppressionProjetService suppression;

  @Autowired
  UtilisateurService comptes;

  @Autowired
  EquipeRepository equipes;

  @Autowired
  MembreEquipeRepository membres;

  @Autowired
  ProjetRepository projets;

  @Autowired
  TacheRepository taches;

  @Autowired
  RoleRepository roles;

  @Autowired
  UtilisateurRepository utilisateurs;

  @Autowired
  AffectationTacheRepository affectations;

  @Autowired
  FeuilleTempsRepository feuilles;

  @Autowired
  SaisieTempsRepository saisies;

  @Autowired
  JdbcTemplate jdbc;

  Projet source, second;
  Utilisateur manager, autre, admin, employe, inactif;

  Authentication auth(Utilisateur u) {
    return new UsernamePasswordAuthenticationToken(
      u.getCourriel(),
      "",
      List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole().getCodeRole()))
    );
  }

  @BeforeEach
  void preparer() {
    membres.deleteAllInBatch();
    jdbc.update("update equipe set id_equipe_parente=null");
    equipes.deleteAllInBatch();
    saisies.deleteAllInBatch();
    feuilles.deleteAllInBatch();
    affectations.deleteAllInBatch();
    jdbc.update("update tache set id_tache_parente=null");
    taches.deleteAllInBatch();
    projets.deleteAllInBatch();
    utilisateurs.deleteAllInBatch();
    roles.deleteAllInBatch();
    Role r = new Role();
    r.setCodeRole("GESTIONNAIRE");
    roles.saveAndFlush(r);
    Role a = new Role();
    a.setCodeRole("ADMIN");
    roles.saveAndFlush(a);
    Role e = new Role();
    e.setCodeRole("EMPLOYE");
    roles.saveAndFlush(e);
    manager = compte("manager@lag.ca", r);
    autre = compte("autre@lag.ca", r);
    admin = compte("admin@lag.ca", a);
    employe = compte("employe@lag.ca", e);
    inactif = compte("inactif@lag.ca", e);
    inactif.setEstActif(false);
    utilisateurs.saveAndFlush(inactif);
    source = projet("PRJ-SOURCE", manager);
    second = projet("PRJ-SECOND", autre);
  }

  Utilisateur compte(String email, Role r) {
    Utilisateur u = new Utilisateur();
    u.setCourriel(email);
    u.setNom("Compte");
    u.setPrenom("Test");
    u.setRole(r);
    u.setMotDePasseHash("hash-test");
    return utilisateurs.saveAndFlush(u);
  }

  Projet projet(String code, Utilisateur u) {
    Projet p = new Projet();
    p.setCodeProjet(code);
    p.setTitre(code);
    p.setGestionnaire(u);
    p.setStatutProjet("EN_ATTENTE");
    return projets.saveAndFlush(p);
  }

  EquipeDto.Reponse creer(String nom, Integer parent) {
    return service.creer(
      source.getIdProjet(),
      new EquipeDto.Enregistrement(nom, parent),
      auth(manager)
    );
  }

  EquipeDto.Reponse ajouter(Integer id) {
    return service.ajouter(
      source.getIdProjet(),
      id,
      employe.getIdUtilisateur(),
      auth(manager)
    );
  }

  int statut(Runnable action) {
    return assertThrows(ResponseStatusException.class, action::run)
      .getStatusCode()
      .value();
  }

  @Test
  void creeEquipesEtSousEquipesDuMemeProjet() {
    var a = creer("Analyse", null);
    var b = creer("Frontend", a.idEquipe());
    var c = creer("Mobile", b.idEquipe());
    var r = service.lister(source.getIdProjet(), auth(manager));
    assertEquals(3, r.equipes().size());
    assertEquals(
      List.of(1, 2, 3),
      r.equipes().stream().map(EquipeDto.Reponse::niveau).toList()
    );
    assertEquals(a.idEquipe(), b.idEquipeParente());
    assertEquals(b.idEquipe(), c.idEquipeParente());
    assertEquals(manager.getIdUtilisateur(), r.projet().idGestionnaire());
  }

  @Test
  void parentAutreProjetRefuse() {
    var e = service.creer(
      second.getIdProjet(),
      new EquipeDto.Enregistrement("Autre", null),
      auth(autre)
    );
    assertEquals(400, statut(() -> creer("Interdit", e.idEquipe())));
    assertEquals(1, equipes.count());
  }

  @Test
  void cycleEtAutoParentRefuses() {
    var a = creer("A", null);
    var b = creer("B", a.idEquipe());
    assertEquals(
      400,
      statut(() ->
        service.modifier(
          source.getIdProjet(),
          a.idEquipe(),
          new EquipeDto.Enregistrement("A", a.idEquipe()),
          auth(manager)
        )
      )
    );
    assertEquals(
      400,
      statut(() ->
        service.modifier(
          source.getIdProjet(),
          a.idEquipe(),
          new EquipeDto.Enregistrement("A", b.idEquipe()),
          auth(manager)
        )
      )
    );
    assertNull(
      service
        .consulter(source.getIdProjet(), a.idEquipe(), auth(manager))
        .idEquipeParente()
    );
  }

  @Test
  void renommeEtDeplaceEquipeAvecSesMembres() {
    var a = creer("A", null);
    var b = creer("B", a.idEquipe());
    ajouter(b.idEquipe());
    var r = service.modifier(
      source.getIdProjet(),
      b.idEquipe(),
      new EquipeDto.Enregistrement("Renommée", null),
      auth(manager)
    );
    assertEquals("Renommée", r.nom());
    assertEquals(1, r.niveau());
    assertNull(r.idEquipeParente());
    assertEquals(1, r.membres().size());
  }

  @Test
  void employePeutAppartenirAPlusieursEquipesEtProjets() {
    var a = creer("A", null);
    var b = creer("B", a.idEquipe());
    ajouter(a.idEquipe());
    ajouter(b.idEquipe());
    var c = service.creer(
      second.getIdProjet(),
      new EquipeDto.Enregistrement("C", null),
      auth(autre)
    );
    service.ajouter(
      second.getIdProjet(),
      c.idEquipe(),
      employe.getIdUtilisateur(),
      auth(autre)
    );
    assertEquals(3, membres.count());
    assertEquals(
      1,
      service
        .lister(source.getIdProjet(), auth(manager))
        .nombreMembresDistincts()
    );
    assertEquals(
      1,
      service.lister(second.getIdProjet(), auth(autre)).nombreMembresDistincts()
    );
  }

  @Test
  void ajoutNaffecteAucuneTache() {
    Tache t = new Tache();
    t.setProjet(source);
    t.setNomTache("Tâche");
    taches.saveAndFlush(t);
    ajouter(creer("A", null).idEquipe());
    assertEquals(0, affectations.count());
  }

  @Test
  void retraitConserveAffectationsEtAutresEquipes() {
    Tache t = new Tache();
    t.setProjet(source);
    t.setNomTache("Tâche");
    taches.saveAndFlush(t);
    affectations.saveAndFlush(
      new AffectationTache(t.getIdTache(), employe.getIdUtilisateur())
    );
    var a = creer("A", null);
    var b = creer("B", null);
    ajouter(a.idEquipe());
    ajouter(b.idEquipe());
    service.retirer(
      source.getIdProjet(),
      a.idEquipe(),
      employe.getIdUtilisateur(),
      auth(manager)
    );
    assertEquals(1, membres.count());
    assertTrue(
      membres.existsById(
        new MembreEquipeId(b.idEquipe(), employe.getIdUtilisateur())
      )
    );
    assertTrue(
      affectations.existsByIdTacheAndIdEmploye(
        t.getIdTache(),
        employe.getIdUtilisateur()
      )
    );
  }

  @Test
  void sousEquipeNheritentPasAutomatiquementDesMembres() {
    var a = creer("A", null);
    var b = creer("B", a.idEquipe());
    ajouter(b.idEquipe());
    assertTrue(
      service
        .consulter(source.getIdProjet(), a.idEquipe(), auth(manager))
        .membres()
        .isEmpty()
    );
  }

  @Test
  void doublonRefuse() {
    var a = creer("A", null);
    ajouter(a.idEquipe());
    assertEquals(409, statut(() -> ajouter(a.idEquipe())));
    assertEquals(1, membres.count());
  }

  @Test
  void membreInactifRefuseALajout() {
    var a = creer("A", null);
    assertEquals(
      400,
      statut(() ->
        service.ajouter(
          source.getIdProjet(),
          a.idEquipe(),
          inactif.getIdUtilisateur(),
          auth(manager)
        )
      )
    );
  }

  @Test
  void compteGestionnaireNePeutPasEtreAjouteCommeEmploye() {
    var a = creer("A", null);
    assertEquals(
      400,
      statut(() ->
        service.ajouter(
          source.getIdProjet(),
          a.idEquipe(),
          autre.getIdUtilisateur(),
          auth(manager)
        )
      )
    );
  }

  @Test
  void desactivationConserveMembreEtPermetRetrait() {
    var a = creer("A", null);
    ajouter(a.idEquipe());
    employe.setEstActif(false);
    utilisateurs.saveAndFlush(employe);
    assertFalse(
      service
        .consulter(source.getIdProjet(), a.idEquipe(), auth(manager))
        .membres()
        .get(0)
        .estActif()
    );
    service.retirer(
      source.getIdProjet(),
      a.idEquipe(),
      employe.getIdUtilisateur(),
      auth(manager)
    );
    assertEquals(0, membres.count());
  }

  @Test
  void autreGestionnaireConsulteEnLectureSeule() {
    creer("A", null);
    assertFalse(
      service.lister(source.getIdProjet(), auth(autre)).projet().modifiable()
    );
    assertEquals(
      403,
      statut(() ->
        service.creer(
          source.getIdProjet(),
          new EquipeDto.Enregistrement("Interdit", null),
          auth(autre)
        )
      )
    );
  }

  @Test
  void toutesLesEcrituresSontInterditesSurProjetAutrui() {
    var a = creer("A", null);
    ajouter(a.idEquipe());
    assertEquals(
      403,
      statut(() ->
        service.modifier(
          source.getIdProjet(),
          a.idEquipe(),
          new EquipeDto.Enregistrement("Interdit", null),
          auth(autre)
        )
      )
    );
    assertEquals(
      403,
      statut(() ->
        service.ajouter(
          source.getIdProjet(),
          a.idEquipe(),
          inactif.getIdUtilisateur(),
          auth(autre)
        )
      )
    );
    assertEquals(
      403,
      statut(() ->
        service.retirer(
          source.getIdProjet(),
          a.idEquipe(),
          employe.getIdUtilisateur(),
          auth(autre)
        )
      )
    );
    assertEquals(
      403,
      statut(() ->
        service.supprimer(
          source.getIdProjet(),
          a.idEquipe(),
          new EquipeDto.Suppression("A"),
          auth(autre)
        )
      )
    );
    assertEquals(1, membres.count());
  }

  @Test
  void administrateurGereLesEquipesDeTousLesProjets() {
    var a = service.creer(
      source.getIdProjet(),
      new EquipeDto.Enregistrement("A", null),
      auth(admin)
    );
    service.ajouter(
      source.getIdProjet(),
      a.idEquipe(),
      employe.getIdUtilisateur(),
      auth(admin)
    );
    assertEquals(
      1,
      service.lister(source.getIdProjet(), auth(admin)).nombreMembresDistincts()
    );
  }

  @Test
  void equipeAutreProjetNePeutPasEtreModifieeParIdentifiant() {
    var a = creer("A", null);
    assertEquals(
      404,
      statut(() ->
        service.modifier(
          second.getIdProjet(),
          a.idEquipe(),
          new EquipeDto.Enregistrement("Interdit", null),
          auth(autre)
        )
      )
    );
  }

  @Test
  void employeEtNonConnecteRefuses() {
    assertEquals(
      403,
      statut(() -> service.lister(source.getIdProjet(), auth(employe)))
    );
    assertEquals(401, statut(() -> service.lister(source.getIdProjet(), null)));
  }

  @Test
  void nomManquantRefuse() {
    assertEquals(400, statut(() -> creer(" ", null)));
    assertEquals(0, equipes.count());
  }

  @Test
  void suppressionParentAvecSousEquipeRefusee() {
    var a = creer("A", null);
    creer("B", a.idEquipe());
    ajouter(a.idEquipe());
    assertEquals(
      409,
      statut(() ->
        service.supprimer(
          source.getIdProjet(),
          a.idEquipe(),
          new EquipeDto.Suppression("A"),
          auth(manager)
        )
      )
    );
    assertEquals(2, equipes.count());
    assertEquals(1, membres.count());
  }

  @Test
  void suppressionEquipeExigeNomExact() {
    var a = creer("A", null);
    assertEquals(
      400,
      statut(() ->
        service.supprimer(
          source.getIdProjet(),
          a.idEquipe(),
          new EquipeDto.Suppression("incorrect"),
          auth(manager)
        )
      )
    );
    assertTrue(equipes.existsById(a.idEquipe()));
  }

  @Test
  void suppressionEquipeRetireMembresSansRetirerAffectations() {
    var a = creer("A", null);
    ajouter(a.idEquipe());
    Tache t = new Tache();
    t.setNomTache("Tâche");
    t.setProjet(source);
    taches.saveAndFlush(t);
    affectations.saveAndFlush(
      new AffectationTache(t.getIdTache(), employe.getIdUtilisateur())
    );
    service.supprimer(
      source.getIdProjet(),
      a.idEquipe(),
      new EquipeDto.Suppression("A"),
      auth(manager)
    );
    assertEquals(0, membres.count());
    assertEquals(0, equipes.count());
    assertEquals(1, affectations.count());
  }

  @Test
  void membreLieProtegeSuppressionDuCompte() {
    ajouter(creer("A", null).idEquipe());
    assertTrue(utilisateurs.possedeEquipes(employe.getIdUtilisateur()));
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
    assertTrue(utilisateurs.existsById(employe.getIdUtilisateur()));
  }

  @Test
  void modeleEtDuplicationNeCopientPasLesEquipes() {
    ajouter(creer("A", null).idEquipe());
    var m = modeles.creer(
      new ModeleDto.Creation(source.getIdProjet(), "Modèle"),
      auth(manager)
    );
    assertTrue(
      equipes
        .findByProjet_IdProjetOrderByIdEquipeAsc(m.modele().idModele())
        .isEmpty()
    );
    var p = modeles.dupliquer(
      m.modele().idModele(),
      new ProjetDto.Enregistrement(
        null,
        "Copie",
        "",
        java.math.BigDecimal.ZERO,
        LocalDate.of(2026, 12, 2),
        LocalDate.of(2026, 12, 3),
        "EN_ATTENTE",
        null
      ),
      auth(manager)
    );
    assertTrue(
      equipes.findByProjet_IdProjetOrderByIdEquipeAsc(p.idProjet()).isEmpty()
    );
    assertEquals(1, membres.count());
  }

  @Test
  void modeleNePeutPasRecevoirEquipe() {
    var m = modeles.creer(
      new ModeleDto.Creation(source.getIdProjet(), "Modèle"),
      auth(manager)
    );
    assertEquals(
      404,
      statut(() ->
        service.creer(
          m.modele().idModele(),
          new EquipeDto.Enregistrement("Interdit", null),
          auth(manager)
        )
      )
    );
  }

  @Test
  void suppressionProjetInclutEquipesEtMembresSansToucherAutreProjet() {
    var a = creer("A", null);
    var b = creer("B", a.idEquipe());
    ajouter(b.idEquipe());
    var c = service.creer(
      second.getIdProjet(),
      new EquipeDto.Enregistrement("C", null),
      auth(autre)
    );
    service.ajouter(
      second.getIdProjet(),
      c.idEquipe(),
      employe.getIdUtilisateur(),
      auth(autre)
    );
    var ap = suppression.preparer(source.getIdProjet(), auth(manager));
    assertEquals(2, ap.nombreEquipes());
    assertEquals(1, ap.nombreAppartenances());
    suppression.supprimer(
      source.getIdProjet(),
      new SuppressionProjetDto.Demande(ap.codeProjet(), ap.empreinte()),
      auth(manager)
    );
    assertEquals(1, equipes.count());
    assertEquals(1, membres.count());
    assertTrue(projets.existsById(second.getIdProjet()));
  }

  @Test
  void nouveauMembreApresApercuBloqueSuppressionProjet() {
    var a = creer("A", null);
    var ap = suppression.preparer(source.getIdProjet(), auth(manager));
    ajouter(a.idEquipe());
    assertEquals(
      409,
      statut(() ->
        suppression.supprimer(
          source.getIdProjet(),
          new SuppressionProjetDto.Demande(ap.codeProjet(), ap.empreinte()),
          auth(manager)
        )
      )
    );
    assertTrue(projets.existsById(source.getIdProjet()));
  }

  @Test
  void renommageEquipeApresApercuBloqueSuppressionProjet() {
    var a = creer("A", null);
    var ap = suppression.preparer(source.getIdProjet(), auth(manager));
    service.modifier(
      source.getIdProjet(),
      a.idEquipe(),
      new EquipeDto.Enregistrement("Renommée", null),
      auth(manager)
    );
    assertEquals(
      409,
      statut(() ->
        suppression.supprimer(
          source.getIdProjet(),
          new SuppressionProjetDto.Demande(ap.codeProjet(), ap.empreinte()),
          auth(manager)
        )
      )
    );
  }
}
