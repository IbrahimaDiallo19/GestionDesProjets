package com.lag.gestion_projets;

import com.lag.gestion_projets.dto.*;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.entity.Role;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql=false,properties={"spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.ANY)
@Import({ModeleService.class,ProjetService.class})
@Transactional(propagation=Propagation.NOT_SUPPORTED)
class ModeleIntegrationTest {
    @Autowired ModeleService service;
    @Autowired ProjetService serviceProjets;
    @Autowired ProjetRepository projets;
    @Autowired TacheRepository taches;
    @Autowired RoleRepository roles;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired AffectationTacheRepository affectations;
    @Autowired FeuilleTempsRepository feuilles;
    @Autowired SaisieTempsRepository saisies;
    @Autowired JdbcTemplate jdbc;
    Utilisateur manager,autre,admin,employe;
    Projet source; Tache racine,enfant,finale;
    Authentication auth( Utilisateur u) { return new UsernamePasswordAuthenticationToken(u.getCourriel(),"",List.of()); }
    @BeforeEach void preparer() {
        saisies.deleteAllInBatch();feuilles.deleteAllInBatch();affectations.deleteAllInBatch();
        jdbc.update("update tache set id_tache_parente=null");taches.deleteAllInBatch();projets.deleteAllInBatch();utilisateurs.deleteAllInBatch();roles.deleteAllInBatch();
        Role r=new Role();r.setCodeRole("GESTIONNAIRE");roles.saveAndFlush(r);
        Role a=new Role();a.setCodeRole("ADMIN");roles.saveAndFlush(a);
        Role e=new Role();e.setCodeRole("EMPLOYE");roles.saveAndFlush(e);
        manager=compte("manager@lag.ca",r);autre=compte("autre@lag.ca",r);admin=compte("admin@lag.ca",a);employe=compte("employe@lag.ca",e);
        source=new Projet();source.setCodeProjet("PRJ-SOURCE");source.setTitre("Projet original");source.setGestionnaire(manager);
        source.setDescription("Description originale");source.setHeuresEstimeesTotales(new BigDecimal("120.50"));
        source.setDateDebut(LocalDate.of(2026,11,30));source.setDateEcheance(LocalDate.of(2026,12,20));source.setStatutProjet("ACTIF");projets.saveAndFlush(source);
        racine=tache(source,null,"Analyse");enfant=tache(source,racine,"Sous-tâche");finale=tache(source,enfant,"Travail final");
    }
    Utilisateur compte(String email,Role role) { Utilisateur u=new Utilisateur();u.setNom("Nom");u.setPrenom("Prenom");u.setCourriel(email);u.setRole(role);u.setMotDePasseHash("hash-test");return utilisateurs.saveAndFlush(u); }
    Tache tache(Projet p,Tache parent,String nom) { Tache t=new Tache();t.setProjet(p);t.setTacheParente(parent);t.setNomTache(nom);t.setDescription("Description "+nom);t.setStatutTache("TERMINEE");t.setHeuresEstimees(new BigDecimal("6.25"));t.setDateEcheance(LocalDate.of(2026,12,12));return taches.saveAndFlush(t); }
    ModeleDto.Detail modele() { return service.creer(new ModeleDto.Creation(source.getIdProjet(),"Modèle réutilisable"),auth(manager)); }
    ProjetDto.Enregistrement demande(Integer responsable) { return new ProjetDto.Enregistrement(null,"Nouveau projet","Description nouvelle",new BigDecimal("60.00"),LocalDate.of(2026,12,3),LocalDate.of(2026,12,17),"EN_ATTENTE",responsable); }
    long nombre(String table) { return jdbc.queryForObject("select count(*) from "+table,Long.class); }
    void donneesTemps() {
        affectations.saveAndFlush(new AffectationTache(finale.getIdTache(),employe.getIdUtilisateur()));
        FeuilleTemps f=new FeuilleTemps(employe,source,LocalDate.of(2026,11,30));f.setStatutFeuille("APPROUVEE");f.setApprobateur(manager);feuilles.saveAndFlush(f);
        SaisieTemps s=new SaisieTemps();s.setFeuille(f);s.setTache(finale);s.setDateTravail(LocalDate.of(2026,12,1));s.setHeures(new BigDecimal("2.50"));s.setNote("Note confidentielle de travail");saisies.saveAndFlush(s);
    }
    void verifierTachesNeuves(Integer idProjet,List<String> noms) {
        var liste=taches.findByProjet_IdProjetOrderByIdTacheAsc(idProjet);assertEquals(noms,liste.stream().map(Tache::getNomTache).toList());
        for (Tache t:liste) { assertNull(t.getDescription());assertNull(t.getDateEcheance());assertEquals(0,t.getHeuresEstimees().signum());assertEquals("ACTIVE",t.getStatutTache());assertEquals(idProjet,t.getProjet().getIdProjet());assertTrue(affectations.findByIdTache(t.getIdTache()).isEmpty()); }
        if(liste.size()>1)assertEquals(liste.get(0).getIdTache(),liste.get(1).getTacheParente().getIdTache());
        if(liste.size()>2)assertEquals(liste.get(1).getIdTache(),liste.get(2).getTacheParente().getIdTache());
    }
    @Test void copieStructureSansDescriptionsDatesHeuresAffectationsNiHistorique() {
        donneesTemps();var m=modele();assertEquals(3,m.modele().nombreTaches());
        verifierTachesNeuves(m.modele().idModele(),List.of("Analyse","Sous-tâche","Travail final"));
        var nouveau=service.dupliquer(m.modele().idModele(),demande(null),auth(manager));
        verifierTachesNeuves(nouveau.idProjet(),List.of("Analyse","Sous-tâche","Travail final"));
        assertNotEquals(source.getCodeProjet(),nouveau.codeProjet());assertNotEquals(m.modele().codeModele(),nouveau.codeProjet());assertEquals(manager.getIdUtilisateur(),nouveau.idGestionnaire());
        assertEquals(1,nombre("affectation_tache"));assertEquals(1,nombre("feuille_temps"));assertEquals(1,nombre("saisie_temps"));
        Tache originale=taches.findById(finale.getIdTache()).orElseThrow();assertEquals("Description Travail final",originale.getDescription());assertEquals("TERMINEE",originale.getStatutTache());assertEquals(new BigDecimal("6.25"),originale.getHeuresEstimees());
        assertEquals("Description originale",projets.findById(source.getIdProjet()).orElseThrow().getDescription());
        assertEquals("Description nouvelle",nouveau.description());assertEquals(new BigDecimal("60.00"),nouveau.heuresEstimeesTotales());
    }
    @Test void modifierSourceNeModifiePasSnapshotDuModele() {
        var m=modele();Tache modifiee=taches.findById(finale.getIdTache()).orElseThrow();modifiee.setNomTache("Autre nom");taches.saveAndFlush(modifiee);
        assertEquals("Travail final",service.consulter(m.modele().idModele(),auth(manager)).taches().get(2).nomTache());
    }
    @Test void modelePartageMaisNouveauProjetAppartientAuDuplicateur() {
        var m=modele();assertFalse(service.consulter(m.modele().idModele(),auth(autre)).modele().supprimable());
        var p=service.dupliquer(m.modele().idModele(),demande(null),auth(autre));assertEquals(autre.getIdUtilisateur(),p.idGestionnaire());
        assertEquals(m,service.consulter(m.modele().idModele(),auth(manager)));
    }
    @Test void suppressionModeleNeToucheNiSourceNiProjetDuplique() {
        var m=modele();var p=service.dupliquer(m.modele().idModele(),demande(null),auth(manager));
        service.supprimer(m.modele().idModele(),new ModeleDto.Suppression(m.modele().nom()),auth(manager));
        assertFalse(projets.existsById(m.modele().idModele()));assertTrue(projets.existsById(source.getIdProjet()));assertTrue(projets.existsById(p.idProjet()));
        assertEquals(3,taches.findByProjet_IdProjetOrderByIdTacheAsc(p.idProjet()).size());assertEquals(6,nombre("tache"));
    }
    @Test void administrateurPeutSupprimerModeleDUnGestionnaire() {
        var m=modele();service.supprimer(m.modele().idModele(),new ModeleDto.Suppression(m.modele().nom()),auth(admin));assertFalse(projets.existsById(m.modele().idModele()));
    }
    @Test void administrateurChoisitGestionnaireActifPourDuplication() {
        var m=modele();var p=service.dupliquer(m.modele().idModele(),demande(autre.getIdUtilisateur()),auth(admin));assertEquals(autre.getIdUtilisateur(),p.idGestionnaire());
    }
    @Test void gestionnaireNePeutPasImposerUnAutreResponsable() {
        var m=modele();long avant=projets.count();
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.dupliquer(m.modele().idModele(),demande(autre.getIdUtilisateur()),auth(manager))).getStatusCode().value());assertEquals(avant,projets.count());
    }
    @Test void nomDeConfirmationIncorrectConserveTout() {
        var m=modele();long avant=taches.count();assertThrows(ResponseStatusException.class,()->service.supprimer(m.modele().idModele(),new ModeleDto.Suppression("incorrect"),auth(manager)));
        assertTrue(projets.existsById(m.modele().idModele()));assertEquals(avant,taches.count());
    }
    @Test void datesIdentiquesRefuseesSansProjetPartiel() {
        var m=modele();long avant=projets.count();var d=demande(null);
        var invalide=new ProjetDto.Enregistrement(null,d.titre(),d.description(),d.heuresEstimeesTotales(),d.dateDebut(),d.dateDebut(),d.statutProjet(),null);
        assertEquals(400,assertThrows(ResponseStatusException.class,()->service.dupliquer(m.modele().idModele(),invalide,auth(manager))).getStatusCode().value());assertEquals(avant,projets.count());
    }
    @Test void modelesAbsentsDesListesDeProjetsEtRefusesCommeProjetOrdinaire() {
        var m=modele();assertEquals(1,serviceProjets.lister(auth(manager),false).size());
        assertEquals(404,assertThrows(ResponseStatusException.class,()->serviceProjets.consulter(m.modele().idModele(),auth(manager))).getStatusCode().value());
        assertEquals(3,service.lister(auth(manager)).get(0).nombreTaches());
    }
    @Test void echecCopieAnnuleModeleEtTachesDejaInserees() {
        finale.setNomTache("RefuserCopie");taches.saveAndFlush(finale);long projetsAvant=projets.count(),tachesAvant=taches.count();
        jdbc.execute("alter table tache add constraint ck_test_copie check (id_projet = "+source.getIdProjet()+" or nom_tache <> 'RefuserCopie')");
        try { assertThrows(DataIntegrityViolationException.class,()->modele());assertEquals(projetsAvant,projets.count());assertEquals(tachesAvant,taches.count()); }
        finally { jdbc.execute("alter table tache drop constraint ck_test_copie"); }
    }
    @Test void echecDuplicationAnnuleNouveauProjetEtTachesDejaInserees() {
        var m=modele();var ids=service.consulter(m.modele().idModele(),auth(manager)).taches();
        Tache n=taches.findById(ids.get(2).idTache()).orElseThrow();n.setNomTache("RefuserDuplication");taches.saveAndFlush(n);
        long projetsAvant=projets.count(),tachesAvant=taches.count();
        jdbc.execute("alter table tache add constraint ck_test_duplication check (id_projet = "+m.modele().idModele()+" or nom_tache <> 'RefuserDuplication')");
        try { assertThrows(DataIntegrityViolationException.class,()->service.dupliquer(m.modele().idModele(),demande(null),auth(manager)));assertEquals(projetsAvant,projets.count());assertEquals(tachesAvant,taches.count()); }
        finally { jdbc.execute("alter table tache drop constraint ck_test_duplication"); }
    }
    @Test void copieEtSuppressionDuneChaineDeQuaranteNiveaux() {
        Tache parent=finale;for(int i=4;i<=40;i++)parent=tache(source,parent,"Niveau "+i);
        var m=modele();assertEquals(40,m.taches().size());assertEquals(40,m.taches().get(39).niveau());
        service.supprimer(m.modele().idModele(),new ModeleDto.Suppression(m.modele().nom()),auth(manager));
        assertFalse(projets.existsById(m.modele().idModele()));assertEquals(40,taches.count());
    }
}
