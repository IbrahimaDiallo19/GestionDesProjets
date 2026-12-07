package com.lag.gestion_projets;

import com.lag.gestion_projets.dto.*;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import com.lag.gestion_projets.service.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ModeleServiceTest {
    final ProjetRepository projets=mock(ProjetRepository.class,withSettings().mockMaker("mock-maker-subclass"));
    final TacheRepository taches=mock(TacheRepository.class,withSettings().mockMaker("mock-maker-subclass"));
    final ModeleRepository modeles=mock(ModeleRepository.class,withSettings().mockMaker("mock-maker-subclass"));
    final UtilisateurRepository utilisateurs=mock(UtilisateurRepository.class,withSettings().mockMaker("mock-maker-subclass"));
    final ProjetService projetService=mock(ProjetService.class,withSettings().mockMaker("mock-maker-subclass"));
    final ModeleService service=new ModeleService(projets,taches,modeles,utilisateurs,projetService);
    final Authentication auth=new UsernamePasswordAuthenticationToken("gestionnaire@lag.ca","",List.of());
    Utilisateur acteur; Projet source,modele;
    final List<Tache> copies=new ArrayList<>();
    record Noeud(Integer id,Integer parent,Integer projetParent,String nom) implements ModeleRepository.Noeud {
        public Integer getIdTache(){return id;} public Integer getIdTacheParente(){return parent;}
        public Integer getIdProjetParent(){return projetParent;} public String getNomTache(){return nom;}
    }
    @BeforeEach void preparer() {
        acteur=utilisateur(1,"GESTIONNAIRE"); source=projet(10,false,acteur); modele=projet(20,true,acteur);
        when(utilisateurs.findByCourriel(auth.getName())).thenReturn(Optional.of(acteur));
        when(projets.verrouillerParIdProjet(10)).thenReturn(Optional.of(source));
        when(projets.verrouillerParIdProjet(20)).thenAnswer(a->Optional.of(modele));
        when(projets.findById(20)).thenAnswer(a->Optional.of(modele));
        when(modeles.chargerStructure(10)).thenReturn(List.of(new Noeud(100,null,null,"Racine"),new Noeud(101,100,10,"Enfant"),new Noeud(102,101,10,"Finale")));
        when(modeles.chargerStructure(20)).thenAnswer(a->copies.stream().map(t->(ModeleRepository.Noeud)new Noeud(t.getIdTache(),t.getTacheParente()==null?null:t.getTacheParente().getIdTache(),t.getTacheParente()==null?null:20,t.getNomTache())).toList());
        when(projets.saveAndFlush(any())).thenAnswer(a->{modele=a.getArgument(0);ReflectionTestUtils.setField(modele,"idProjet",20);return modele;});
        when(taches.save(any())).thenAnswer(a->{Tache t=a.getArgument(0);ReflectionTestUtils.setField(t,"idTache",1000+copies.size());copies.add(t);return t;});
        when(modeles.supprimerTache(anyInt(),eq(20))).thenReturn(1);
    }
    Utilisateur utilisateur(int id,String code) { Utilisateur u=new Utilisateur();ReflectionTestUtils.setField(u,"idUtilisateur",id);Role r=new Role();r.setCodeRole(code);u.setRole(r);u.setPrenom("Test");u.setNom("Compte");return u; }
    Projet projet(int id,boolean template,Utilisateur owner) { Projet p=new Projet();ReflectionTestUtils.setField(p,"idProjet",id);p.setTitre("Modèle test");p.setCodeProjet("CODE-"+id);p.setEstTemplate(template);p.setGestionnaire(owner);return p; }
    void statut(int statut,Runnable action) { assertEquals(statut,assertThrows(ResponseStatusException.class,action::run).getStatusCode().value()); }
    @Test void sauvegardeSeulementNomsEtHierarchie() {
        var resultat=service.creer(new ModeleDto.Creation(10," Modèle propre "),auth);
        assertEquals("Modèle propre",resultat.modele().nom());assertEquals(3,copies.size());
        assertEquals("Racine",copies.get(0).getNomTache());assertNull(copies.get(0).getTacheParente());
        assertSame(copies.get(0),copies.get(1).getTacheParente());assertSame(copies.get(1),copies.get(2).getTacheParente());
        for(Tache t:copies){assertNull(t.getDescription());assertNull(t.getDateEcheance());assertEquals(0,t.getHeuresEstimees().signum());assertEquals("ACTIVE",t.getStatutTache());assertSame(modele,t.getProjet());}
        assertTrue(modele.getEstTemplate());assertNull(modele.getDescription());assertNull(modele.getDateDebut());assertNull(modele.getDateEcheance());assertEquals(0,modele.getHeuresEstimeesTotales().signum());assertSame(acteur,modele.getGestionnaire());
        assertEquals("MOD-",modele.getCodeProjet().substring(0,4));assertFalse(source.getEstTemplate());
    }
    @Test void refuseSauvegardeProjetAutreGestionnaire() { source.setGestionnaire(utilisateur(2,"GESTIONNAIRE"));statut(403,()->service.creer(new ModeleDto.Creation(10,"Nom"),auth));verify(projets,never()).saveAndFlush(any()); }
    @Test void administrateurPeutSauvegarderAutreProjet() { acteur.getRole().setCodeRole("ADMIN");source.setGestionnaire(utilisateur(2,"GESTIONNAIRE"));service.creer(new ModeleDto.Creation(10,"Nom"),auth);assertSame(acteur,modele.getGestionnaire()); }
    @Test void refuseEmployeMemeAvecIdentiteValide() { acteur.getRole().setCodeRole("EMPLOYE");statut(403,()->service.lister(auth)); }
    @Test void refuseCompteInactif() { acteur.setEstActif(false);statut(403,()->service.lister(auth)); }
    @Test void refuseAbsenceConnexion() { statut(401,()->service.lister(null)); }
    @Test void refuseNomVide() { statut(400,()->service.creer(new ModeleDto.Creation(10," "),auth)); }
    @Test void refuseNomTropLong() { statut(400,()->service.creer(new ModeleDto.Creation(10,"x".repeat(101)),auth)); }
    @Test void refuseModeleCommeProjetSource() { source.setEstTemplate(true);statut(400,()->service.creer(new ModeleDto.Creation(10,"Nom"),auth)); }
    @Test void accepteProjetSansTaches() { when(modeles.chargerStructure(10)).thenReturn(List.of());assertEquals(0,service.creer(new ModeleDto.Creation(10,"Vide"),auth).taches().size()); }
    @Test void refuseParentDansUnAutreProjet() { when(modeles.chargerStructure(10)).thenReturn(List.of(new Noeud(100,null,null,"A"),new Noeud(101,100,99,"B")));statut(409,()->service.creer(new ModeleDto.Creation(10,"Nom"),auth));verify(projets,never()).saveAndFlush(any()); }
    @Test void refuseCycleSansCreerDeModele() { when(modeles.chargerStructure(10)).thenReturn(List.of(new Noeud(100,101,10,"A"),new Noeud(101,100,10,"B")));statut(409,()->service.creer(new ModeleDto.Creation(10,"Nom"),auth));verify(projets,never()).saveAndFlush(any()); }
    @Test void refuseParentAbsent() { when(modeles.chargerStructure(10)).thenReturn(List.of(new Noeud(100,999,10,"A")));statut(409,()->service.creer(new ModeleDto.Creation(10,"Nom"),auth)); }
    @Test void profondeurDeDixMilleNiveauxSansRecursion() {
        List<ModeleRepository.Noeud> structure=new ArrayList<>();for(int i=1;i<=10000;i++)structure.add(new Noeud(i,i==1?null:i-1,i==1?null:20,"Tâche "+i));
        when(modeles.chargerStructure(20)).thenReturn(structure);var r=service.consulter(20,auth);
        assertEquals(10000,r.taches().size());assertEquals(10000,r.taches().get(9999).niveau());
    }
    @Test void refuseSuppressionSansNomExact() { statut(400,()->service.supprimer(20,new ModeleDto.Suppression("autre"),auth));verify(projets,never()).delete(any()); }
    @Test void refuseSuppressionAutreGestionnaire() { modele.setGestionnaire(utilisateur(2,"GESTIONNAIRE"));statut(403,()->service.supprimer(20,new ModeleDto.Suppression("Modèle test"),auth)); }
    @Test void refuseDonneesDeTravailDansModele() { when(modeles.contientAffectations(20)).thenReturn(true);statut(409,()->service.supprimer(20,new ModeleDto.Suppression("Modèle test"),auth));verify(projets,never()).delete(any()); }
    @Test void refuseDonneesDeTempsDansModele() { when(modeles.contientSaisies(20)).thenReturn(true);statut(409,()->service.supprimer(20,new ModeleDto.Suppression("Modèle test"),auth)); }
    @Test void refuseFeuilleLieeAuModele() { when(modeles.contientFeuilles(20)).thenReturn(true);statut(409,()->service.supprimer(20,new ModeleDto.Suppression("Modèle test"),auth)); }
    @Test void supprimeEnfantsAvantParents() {
        when(modeles.chargerStructure(20)).thenReturn(List.of(new Noeud(1,null,null,"A"),new Noeud(2,1,20,"B"),new Noeud(3,2,20,"C")));
        service.supprimer(20,new ModeleDto.Suppression("Modèle test"),auth);
        var ordre=inOrder(modeles,projets);ordre.verify(modeles).supprimerTache(3,20);ordre.verify(modeles).supprimerTache(2,20);ordre.verify(modeles).supprimerTache(1,20);ordre.verify(projets).delete(modele);
    }
    @Test void administrateurSupprimeModeleAutreCreateur() { acteur.getRole().setCodeRole("ADMIN");modele.setGestionnaire(utilisateur(2,"GESTIONNAIRE"));service.supprimer(20,new ModeleDto.Suppression("Modèle test"),auth);verify(projets).delete(modele); }
    @Test void routeModeleNeSupprimeJamaisUnProjetNormal() { modele.setEstTemplate(false);statut(404,()->service.supprimer(20,new ModeleDto.Suppression("Modèle test"),auth));verify(projets,never()).delete(any()); }
    @Test void duplicationDelegueValidationEtCodeAuServiceProjet() {
        var demande=new ProjetDto.Enregistrement(null,"Nouveau","",BigDecimal.TEN,LocalDate.of(2026,12,2),LocalDate.of(2026,12,3),"ACTIF",null);
        var reponse=new ProjetDto.Reponse(30,"PRJ-UNIQUE","Nouveau","",BigDecimal.TEN,demande.dateDebut(),demande.dateEcheance(),"ACTIF",1,"Test","Compte",true);
        Projet nouveau=projet(30,false,acteur);when(projets.findById(30)).thenReturn(Optional.of(nouveau));when(projetService.creer(demande,auth)).thenReturn(reponse);
        when(modeles.chargerStructure(20)).thenReturn(List.of(new Noeud(1,null,null,"A"),new Noeud(2,1,20,"B")));
        assertSame(reponse,service.dupliquer(20,demande,auth));assertEquals(2,copies.size());assertSame(nouveau,copies.get(0).getProjet());assertEquals("CODE-20",modele.getCodeProjet());
    }
}
