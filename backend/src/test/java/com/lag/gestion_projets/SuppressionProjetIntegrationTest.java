package com.lag.gestion_projets;

import com.lag.gestion_projets.dto.*;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.entity.Role;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest(showSql=false,properties={"spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.database-platform=org.hibernate.dialect.H2Dialect"})
@AutoConfigureTestDatabase(replace=AutoConfigureTestDatabase.Replace.ANY)
@Import({SuppressionProjetService.class,ProjetService.class,ModeleService.class,ApprobationService.class,FeuilleTempsService.class})
@Transactional(propagation=Propagation.NOT_SUPPORTED)
class SuppressionProjetIntegrationTest {
    @Autowired SuppressionProjetService service;
    @Autowired ModeleService modeles;
    @Autowired ApprobationService approbation;
    @Autowired ProjetRepository projets;
    @Autowired TacheRepository taches;
    @Autowired RoleRepository roles;
    @Autowired UtilisateurRepository utilisateurs;
    @Autowired AffectationTacheRepository affectations;
    @Autowired FeuilleTempsRepository feuilles;
    @Autowired SaisieTempsRepository saisies;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    Utilisateur manager,autre,admin,employe; Projet source;Tache racine,finale;
    Authentication auth(Utilisateur u){return new UsernamePasswordAuthenticationToken(u.getCourriel(),"",List.of(new SimpleGrantedAuthority("ROLE_"+u.getRole().getCodeRole())));}
    @BeforeEach void preparer(){
        saisies.deleteAllInBatch();feuilles.deleteAllInBatch();affectations.deleteAllInBatch();jdbc.update("update tache set id_tache_parente=null");
        taches.deleteAllInBatch();projets.deleteAllInBatch();utilisateurs.deleteAllInBatch();roles.deleteAllInBatch();
        Role r=new Role();r.setCodeRole("GESTIONNAIRE");roles.saveAndFlush(r);Role a=new Role();a.setCodeRole("ADMIN");roles.saveAndFlush(a);Role e=new Role();e.setCodeRole("EMPLOYE");roles.saveAndFlush(e);
        manager=compte("manager@lag.ca",r);autre=compte("autre@lag.ca",r);admin=compte("admin@lag.ca",a);employe=compte("employe@lag.ca",e);
        source=projet("PRJ-SOURCE",manager);racine=tache(source,null,"Racine");Tache enfant=tache(source,racine,"Enfant");finale=tache(source,enfant,"Finale");
    }
    Utilisateur compte(String email,Role r){Utilisateur u=new Utilisateur();u.setNom("Compte");u.setPrenom("Test");u.setCourriel(email);u.setRole(r);u.setMotDePasseHash("hash-test");return utilisateurs.saveAndFlush(u);}
    Projet projet(String code,Utilisateur responsable){Projet p=new Projet();p.setCodeProjet(code);p.setTitre("Projet "+code);p.setGestionnaire(responsable);p.setStatutProjet("EN_ATTENTE");return projets.saveAndFlush(p);}
    Tache tache(Projet p,Tache parent,String nom){Tache t=new Tache();t.setProjet(p);t.setTacheParente(parent);t.setNomTache(nom);return taches.saveAndFlush(t);}
    FeuilleTemps temps(Projet p,Tache t,String statut){
        FeuilleTemps f=new FeuilleTemps(employe,p,LocalDate.of(2026,11,30));f.setStatutFeuille(statut);feuilles.saveAndFlush(f);
        SaisieTemps s=new SaisieTemps();s.setFeuille(f);s.setTache(t);s.setDateTravail(LocalDate.of(2026,12,1));s.setHeures(new BigDecimal("2.50"));s.setNote("Travail effectué");saisies.saveAndFlush(s);return f;
    }
    SuppressionProjetDto.Demande confirmer(SuppressionProjetDto.Apercu a){return new SuppressionProjetDto.Demande(a.codeProjet(),a.empreinte());}
    void effacer(){service.supprimer(source.getIdProjet(),confirmer(service.preparer(source.getIdProjet(),auth(manager))),auth(manager));}
    void reste(){assertTrue(projets.existsById(source.getIdProjet()));assertEquals(3,taches.findByProjet_IdProjetOrderByIdTacheAsc(source.getIdProjet()).size());}
    int statut(Runnable action){return assertThrows(ResponseStatusException.class,action::run).getStatusCode().value();}
    @Test void supprimeProjetEtTachesSansToucherAuxComptes(){effacer();assertFalse(projets.existsById(source.getIdProjet()));assertEquals(0,taches.count());assertEquals(4,utilisateurs.count());assertEquals(3,roles.count());}
    @Test void apercuAfficheToutesLesConsequences(){temps(source,finale,"BROUILLON");affectations.saveAndFlush(new AffectationTache(finale.getIdTache(),employe.getIdUtilisateur()));var a=service.preparer(source.getIdProjet(),auth(manager));assertTrue(a.possible());assertEquals(3,a.nombreTaches());assertEquals(1,a.nombreAffectations());assertEquals(1,a.nombreFeuilles());assertEquals(1,a.nombreSaisies());assertEquals(new BigDecimal("2.50"),a.heuresNonApprouvees());assertEquals(64,a.empreinte().length());}
    @ParameterizedTest @ValueSource(strings={"BROUILLON","SOUMISE","REJETEE"}) void supprimeUniquementLesTempsNonApprouvesDuProjet(String statut){
        temps(source,finale,statut);affectations.saveAndFlush(new AffectationTache(finale.getIdTache(),employe.getIdUtilisateur()));
        Projet autreProjet=projet("PRJ-AUTRE",autre);Tache autreTache=tache(autreProjet,null,"Autre");temps(autreProjet,autreTache,"APPROUVEE");
        effacer();assertEquals(1,projets.count());assertTrue(projets.existsById(autreProjet.getIdProjet()));assertEquals(1,taches.count());assertEquals(1,feuilles.count());assertEquals(1,saisies.count());assertEquals(0,affectations.count());
    }
    @Test void projetCompletePeutEtreSupprime(){source.setStatutProjet("COMPLETE");projets.saveAndFlush(source);effacer();assertFalse(projets.existsById(source.getIdProjet()));}
    @ParameterizedTest @ValueSource(booleans={false,true}) void projetActifRefuseMemePourAdministrateur(boolean administrateur){source.setStatutProjet("ACTIF");projets.saveAndFlush(source);var acteur=auth(administrateur?admin:manager);var a=service.preparer(source.getIdProjet(),acteur);assertFalse(a.possible());assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),acteur)));reste();}
    @ParameterizedTest @ValueSource(booleans={false,true}) void heuresApprouveesIntouchablesPourTous(boolean administrateur){temps(source,finale,"APPROUVEE");var acteur=auth(administrateur?admin:manager);var a=service.preparer(source.getIdProjet(),acteur);assertFalse(a.possible());assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),acteur)));reste();assertEquals(1,saisies.count());assertEquals(1,feuilles.count());}
    @Test void feuilleApprouveeVideResteProtegee(){FeuilleTemps f=new FeuilleTemps(employe,source,LocalDate.of(2026,11,30));f.setStatutFeuille("APPROUVEE");feuilles.saveAndFlush(f);assertFalse(service.preparer(source.getIdProjet(),auth(manager)).possible());}
    @Test void autreGestionnaireNePeutNiPreparerNiSupprimer(){assertEquals(403,statut(()->service.preparer(source.getIdProjet(),auth(autre))));assertEquals(403,statut(()->service.supprimer(source.getIdProjet(),null,auth(autre))));reste();}
    @Test void administrateurSupprimeProjetAutreGestionnaire(){var a=service.preparer(source.getIdProjet(),auth(admin));service.supprimer(source.getIdProjet(),confirmer(a),auth(admin));assertFalse(projets.existsById(source.getIdProjet()));}
    @Test void employeRefuse(){assertEquals(403,statut(()->service.preparer(source.getIdProjet(),auth(employe))));reste();}
    @Test void compteDesactiveRefuse(){manager.setEstActif(false);utilisateurs.saveAndFlush(manager);assertEquals(403,statut(()->service.preparer(source.getIdProjet(),auth(manager))));}
    @Test void absenceConnexionRefusee(){assertEquals(401,statut(()->service.preparer(source.getIdProjet(),null)));}
    @Test void codeIncorrectConserveProjet(){var a=service.preparer(source.getIdProjet(),auth(manager));assertEquals(400,statut(()->service.supprimer(source.getIdProjet(),new SuppressionProjetDto.Demande("incorrect",a.empreinte()),auth(manager))));reste();}
    @Test void nouvelleTacheApresApercuExigeNouvelleConfirmation(){var a=service.preparer(source.getIdProjet(),auth(manager));tache(source,racine,"Nouvelle tâche");assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));assertEquals(4,taches.count());}
    @Test void modificationSansChangementDeCompteExigeNouvelleConfirmation(){var a=service.preparer(source.getIdProjet(),auth(manager));finale.setNomTache("Renommée");taches.saveAndFlush(finale);assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));reste();}
    @Test void nouvelleSaisieApresApercuBloqueSuppression(){var a=service.preparer(source.getIdProjet(),auth(manager));temps(source,finale,"BROUILLON");assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));reste();assertEquals(1,saisies.count());}
    @Test void noteModifieeApresApercuBloqueSuppression(){temps(source,finale,"BROUILLON");var a=service.preparer(source.getIdProjet(),auth(manager));SaisieTemps s=saisies.findAll().get(0);s.setNote("Note modifiée");saisies.saveAndFlush(s);assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));reste();}
    @Test void nouvelleAffectationApresApercuBloqueSuppression(){var a=service.preparer(source.getIdProjet(),auth(manager));affectations.saveAndFlush(new AffectationTache(finale.getIdTache(),employe.getIdUtilisateur()));assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));reste();}
    @Test void approbationApresApercuBloqueSuppression(){FeuilleTemps f=temps(source,finale,"SOUMISE");var a=service.preparer(source.getIdProjet(),auth(manager));approbation.approuver(f.getIdFeuille(),auth(manager));assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));assertEquals("APPROUVEE",feuilles.findById(f.getIdFeuille()).orElseThrow().getStatutFeuille());reste();}
    @Test void aucunModeleSupprimeParCetteRoute(){var m=modeles.creer(new ModeleDto.Creation(source.getIdProjet(),"Modèle"),auth(manager));assertEquals(404,statut(()->service.preparer(m.modele().idModele(),auth(manager))));assertTrue(projets.existsById(m.modele().idModele()));}
    @Test void modeleEnregistreAvantSuppressionResteDisponible(){var m=modeles.creer(new ModeleDto.Creation(source.getIdProjet(),"Modèle"),auth(manager));effacer();assertTrue(projets.existsById(m.modele().idModele()));assertEquals(3,modeles.consulter(m.modele().idModele(),auth(manager)).taches().size());}
    @Test void chaineDeQuaranteNiveauxSupprimeeSansCascadeProfonde(){Tache parent=finale;for(int i=4;i<=40;i++)parent=tache(source,parent,"Niveau "+i);effacer();assertEquals(0,taches.count());}
    @Test void enfantDunAutreProjetBloqueTouteSuppression(){Projet autreProjet=projet("PRJ-AUTRE",autre);Tache externe=tache(autreProjet,racine,"Lien incohérent");var a=service.preparer(source.getIdProjet(),auth(manager));assertFalse(a.possible());assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));assertTrue(taches.existsById(externe.getIdTache()));reste();}
    @Test void feuilleEtTacheDeProjetsDifferentsBloquentSuppression(){Projet autreProjet=projet("PRJ-AUTRE",autre);temps(autreProjet,finale,"BROUILLON");assertFalse(service.preparer(source.getIdProjet(),auth(manager)).possible());reste();assertEquals(1,saisies.count());}
    @Test void cycleDansLesTachesBloqueSuppressionSansBoucle(){racine.setTacheParente(finale);taches.saveAndFlush(racine);var a=service.preparer(source.getIdProjet(),auth(manager));assertFalse(a.possible());assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));reste();}
    @Test void parentDansAutreProjetBloqueSuppression(){Projet p=projet("PRJ-EXTERNE",autre);Tache externe=tache(p,null,"Parent externe");racine.setTacheParente(externe);taches.saveAndFlush(racine);var a=service.preparer(source.getIdProjet(),auth(manager));assertFalse(a.possible());assertEquals(409,statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));assertTrue(taches.existsById(externe.getIdTache()));reste();}
    @Test void echecFinalAnnuleToutesLesSuppressionsPrecedentes(){
        temps(source,finale,"BROUILLON");affectations.saveAndFlush(new AffectationTache(finale.getIdTache(),employe.getIdUtilisateur()));var a=service.preparer(source.getIdProjet(),auth(manager));
        jdbc.execute("create table lien_projet_test (id int primary key, id_projet int references projet(id_projet))");jdbc.update("insert into lien_projet_test values (1, ?)",source.getIdProjet());
        try{assertThrows(DataIntegrityViolationException.class,()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager)));reste();assertEquals(1,feuilles.count());assertEquals(1,saisies.count());assertEquals(1,affectations.count());}
        finally{jdbc.execute("drop table lien_projet_test");}
    }
    @Test void approbationConcurrenteTermineeAvantSuppressionEstRespectee() throws Exception {
        FeuilleTemps f=temps(source,finale,"SOUMISE");var a=service.preparer(source.getIdProjet(),auth(manager));
        var approuvee=new CountDownLatch(1);var terminer=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try{
            var approver=pool.submit(()->new TransactionTemplate(transactions).execute(tx->{approbation.approuver(f.getIdFeuille(),auth(manager));approuvee.countDown();try{if(!terminer.await(5,TimeUnit.SECONDS))throw new IllegalStateException("Attente dépassée");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}return true;}));
            assertTrue(approuvee.await(5,TimeUnit.SECONDS));
            var deletion=pool.submit(()->statut(()->service.supprimer(source.getIdProjet(),confirmer(a),auth(manager))));
            assertThrows(TimeoutException.class,()->deletion.get(200,TimeUnit.MILLISECONDS));terminer.countDown();
            assertTrue(approver.get(5,TimeUnit.SECONDS));assertEquals(409,deletion.get(5,TimeUnit.SECONDS));reste();assertEquals("APPROUVEE",feuilles.findById(f.getIdFeuille()).orElseThrow().getStatutFeuille());assertEquals(1,saisies.count());
        }finally{terminer.countDown();pool.shutdownNow();}
    }
}
