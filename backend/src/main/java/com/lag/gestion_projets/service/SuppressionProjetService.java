package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import com.lag.gestion_projets.dto.SuppressionProjetDto;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class SuppressionProjetService {
    private final ProjetRepository projets;
    private final UtilisateurRepository utilisateurs;
    private final SuppressionProjetRepository donnees;
    public SuppressionProjetService(ProjetRepository projets,UtilisateurRepository utilisateurs,SuppressionProjetRepository donnees) {
        this.projets=projets;this.utilisateurs=utilisateurs;this.donnees=donnees;
    }
    public SuppressionProjetDto.Apercu preparer(Integer id,Authentication auth) { return charger(id,auth).apercu(); }
    public void supprimer(Integer id,SuppressionProjetDto.Demande demande,Authentication auth) {
        Etat etat=charger(id,auth);var apercu=etat.apercu();
        if (!apercu.possible()) throw erreur(HttpStatus.CONFLICT,apercu.motifRefus());
        if (demande==null || demande.confirmationCode()==null || !apercu.codeProjet().equals(demande.confirmationCode().strip()))
            throw erreur(HttpStatus.BAD_REQUEST,"Recopiez exactement le code du projet pour confirmer la suppression.");
        if (!apercu.empreinte().equals(demande.empreinte()))
            throw erreur(HttpStatus.CONFLICT,"Le projet ou ses données ont changé. Fermez cette fenêtre puis consultez le nouvel aperçu avant de confirmer.");
        // Les feuilles restent verrouillées jusqu'au COMMIT : elles ne peuvent pas être approuvées entre le contrôle et l'effacement.
        verifierNombre(donnees.supprimerSaisies(id),apercu.nombreSaisies());
        verifierNombre(donnees.supprimerFeuilles(id),apercu.nombreFeuilles());
        verifierNombre(donnees.supprimerAffectations(id),apercu.nombreAffectations());
        for(Integer commentaire:ordreCommentaires(etat.commentaires(),id))verifierNombre(donnees.supprimerCommentaire(commentaire,id),1);
        for (Integer tache:ordreSuppression(etat.taches(),id)) verifierNombre(donnees.supprimerTache(tache,id),1);
        verifierNombre(donnees.supprimerMembres(id),apercu.nombreAppartenances());
        var ordreEquipes=HierarchieEquipes.ordonner(etat.equipes(),id);
        for(int i=ordreEquipes.size()-1;i>=0;i--)verifierNombre(donnees.supprimerEquipe(ordreEquipes.get(i).equipe().getIdEquipe(),id),1);
        // Effacement direct puis vidage du contexte : les entités lues pour l'aperçu ne doivent plus référencer le projet supprimé.
        verifierNombre(donnees.supprimerProjet(id),1);
    }
    private record Etat(Projet projet,List<Tache> taches,List<Equipe> equipes,List<Commentaire> commentaires,SuppressionProjetDto.Apercu apercu) {}
    private Etat charger(Integer id,Authentication auth) {
        Utilisateur acteur=acteur(auth);
        Projet p=projets.verrouillerParIdProjet(id).filter(v->!Boolean.TRUE.equals(v.getEstTemplate()))
            .orElseThrow(()->erreur(HttpStatus.NOT_FOUND,"Projet introuvable. Utilisez la section Modèles pour supprimer un modèle."));
        if (!"ADMIN".equals(acteur.getRole().getCodeRole()) && !Objects.equals(acteur.getIdUtilisateur(),p.getGestionnaire().getIdUtilisateur()))
            throw erreur(HttpStatus.FORBIDDEN,"Seuls le gestionnaire responsable et l'administrateur peuvent supprimer ce projet.");
        // Les décisions de temps verrouillent d'abord les feuilles ; les lire avant les tâches évite un ordre inverse avec une saisie.
        var feuilles=donnees.verrouillerFeuilles(id);
        var saisies=donnees.verrouillerSaisies(id);
        var taches=donnees.verrouillerTaches(id);
        var affectations=donnees.verrouillerAffectations(id);
        var equipes=donnees.verrouillerEquipes(id);
        var membres=donnees.verrouillerMembres(id);
        var commentaires=donnees.verrouillerCommentaires(id);
        String refus="";
        if ("ACTIF".equals(p.getStatutProjet())) refus="Un projet actif ne peut pas être supprimé. Modifiez d'abord son statut si sa clôture est justifiée.";
        else if (!Set.of("EN_ATTENTE","COMPLETE").contains(p.getStatutProjet()==null?"":p.getStatutProjet())) refus="Le statut du projet ne permet pas sa suppression.";
        else if (feuilles.stream().anyMatch(f->FeuilleTemps.APPROUVEE.equals(f.getStatutFeuille()))) refus="Suppression refusée : ce projet contient des feuilles ou des heures approuvées. Leur historique doit être conservé.";
        else if (feuilles.stream().anyMatch(f->!Objects.equals(id,f.getProjet().getIdProjet()))
                || saisies.stream().anyMatch(s->!Objects.equals(id,s.getFeuille().getProjet().getIdProjet()) || !Objects.equals(id,s.getTache().getProjet().getIdProjet()))
                || taches.stream().anyMatch(t->!Objects.equals(id,t.getProjet().getIdProjet()))) refus="Suppression refusée : des liens incohérents concernent un autre projet. Aucune donnée ne sera effacée.";
        if (refus.isEmpty()) {
            try { ordreSuppression(taches,id); }
            catch (ResponseStatusException e) { refus=e.getReason(); }
        }
        if(refus.isEmpty()){
            try{HierarchieEquipes.ordonner(equipes,id);}
            catch(IllegalStateException e){refus=e.getMessage();}
        }
        if(refus.isEmpty()){try{ordreCommentaires(commentaires,id);}catch(ResponseStatusException e){refus=e.getReason();}}
        Empreinte empreinte=new Empreinte();
        empreinte.ajouter(p.getIdProjet(),p.getCodeProjet(),p.getTitre(),p.getStatutProjet(),p.getDescription(),p.getHeuresEstimeesTotales(),p.getDateDebut(),p.getDateEcheance(),p.getGestionnaire().getIdUtilisateur());
        for (Tache t:taches) empreinte.ajouter(t.getIdTache(),t.getProjet().getIdProjet(),t.getTacheParente()==null?null:t.getTacheParente().getIdTache(),t.getNomTache(),t.getDescription(),t.getHeuresEstimees(),t.getStatutTache(),t.getDateEcheance());
        for (AffectationTache a:affectations) empreinte.ajouter(a.getIdTache(),a.getIdEmploye());
        for (FeuilleTemps f:feuilles) empreinte.ajouter(f.getIdFeuille(),f.getProjet().getIdProjet(),f.getEmploye().getIdUtilisateur(),f.getSemaineDebut(),f.getStatutFeuille(),f.getDateSoumission(),f.getDateDecision(),f.getMotifRejet(),f.getApprobateur()==null?null:f.getApprobateur().getIdUtilisateur());
        for(Equipe e:equipes)empreinte.ajouter(e.getIdEquipe(),e.getProjet().getIdProjet(),e.getNom(),e.getEquipeParente()==null?null:e.getEquipeParente().getIdEquipe());
        for(MembreEquipe m:membres)empreinte.ajouter(m.getIdEquipe(),m.getIdEmploye());
        for(Commentaire c:commentaires)empreinte.ajouter(c.getIdCommentaire(),c.getTache().getIdTache(),c.getAuteur().getIdUtilisateur(),c.getParent()==null?null:c.getParent().getIdCommentaire(),c.getContenu(),c.getDatePublication(),c.getDateModification(),c.isARecuReponse());
        BigDecimal heures=BigDecimal.ZERO;
        for (SaisieTemps s:saisies) {
            empreinte.ajouter(s.getIdSaisie(),s.getTache().getIdTache(),s.getFeuille().getIdFeuille(),s.getDateTravail(),s.getHeures(),s.getNote(),s.getDateCreation(),s.getDateModification());
            if (!FeuilleTemps.APPROUVEE.equals(s.getFeuille().getStatutFeuille())) heures=heures.add(s.getHeures());
        }
        return new Etat(p,taches,equipes,commentaires,new SuppressionProjetDto.Apercu(id,p.getCodeProjet(),p.getTitre(),p.getStatutProjet(),
            taches.size(),affectations.size(),feuilles.size(),saisies.size(),heures,equipes.size(),membres.size(),commentaires.size(),refus.isEmpty(),refus,empreinte.finir()));
    }
    private List<Integer> ordreCommentaires(List<Commentaire> liste,Integer projet){
        Map<Integer,Commentaire> index=new LinkedHashMap<>();Map<Integer,Integer> enfants=new HashMap<>();
        for(var c:liste){if(!Objects.equals(c.getTache().getProjet().getIdProjet(),projet))throw hierarchie();index.put(c.getIdCommentaire(),c);enfants.put(c.getIdCommentaire(),0);}
        for(var c:liste)if(c.getParent()!=null){var parent=index.get(c.getParent().getIdCommentaire());if(parent==null||!Objects.equals(parent.getTache().getIdTache(),c.getTache().getIdTache()))throw hierarchie();enfants.compute(parent.getIdCommentaire(),(k,v)->v+1);}
        ArrayDeque<Integer> file=new ArrayDeque<>();enfants.forEach((id,n)->{if(n==0)file.add(id);});List<Integer> ordre=new ArrayList<>();
        while(!file.isEmpty()){Integer id=file.remove();ordre.add(id);var parent=index.get(id).getParent();if(parent!=null&&enfants.compute(parent.getIdCommentaire(),(k,v)->v-1)==0)file.add(parent.getIdCommentaire());}
        if(ordre.size()!=liste.size())throw hierarchie();return ordre;
    }
    private List<Integer> ordreSuppression(List<Tache> taches,Integer idProjet) {
        Map<Integer,Integer> enfants=new LinkedHashMap<>(),parents=new HashMap<>();
        for (Tache t:taches) if (enfants.put(t.getIdTache(),0)!=null || !Objects.equals(idProjet,t.getProjet().getIdProjet())) throw hierarchie();
        for (Tache t:taches) if(t.getTacheParente()!=null) {
            Integer parent=t.getTacheParente().getIdTache();if(!enfants.containsKey(parent)) throw hierarchie();
            parents.put(t.getIdTache(),parent);enfants.put(parent,enfants.get(parent)+1);
        }
        ArrayDeque<Integer> file=new ArrayDeque<>();enfants.forEach((i,n)->{if(n==0)file.add(i);});
        List<Integer> ordre=new ArrayList<>();
        while(!file.isEmpty()) {Integer i=file.remove();ordre.add(i);Integer parent=parents.get(i);
            if(parent!=null && enfants.compute(parent,(k,v)->v-1)==0)file.add(parent);
        }
        if(ordre.size()!=taches.size())throw hierarchie();return ordre;
    }
    private Utilisateur acteur(Authentication auth) {
        if(auth==null || !auth.isAuthenticated())throw erreur(HttpStatus.UNAUTHORIZED,"Reconnectez-vous.");
        Utilisateur u=utilisateurs.findByCourriel(auth.getName()).orElseThrow(()->erreur(HttpStatus.UNAUTHORIZED,"Compte introuvable."));
        if(!Boolean.TRUE.equals(u.getEstActif()) || u.getRole()==null || !Set.of("ADMIN","GESTIONNAIRE").contains(u.getRole().getCodeRole()))
            throw erreur(HttpStatus.FORBIDDEN,"Accès réservé aux gestionnaires et administrateurs actifs.");
        return u;
    }
    private void verifierNombre(long reel,long attendu) {if(reel!=attendu)throw erreur(HttpStatus.CONFLICT,"Les données ont changé pendant l'opération. La suppression a été annulée.");}
    private ResponseStatusException hierarchie(){return erreur(HttpStatus.CONFLICT,"La hiérarchie des tâches est incohérente. Aucune donnée ne sera supprimée.");}
    private ResponseStatusException erreur(HttpStatus code,String message){return new ResponseStatusException(code,message);}
    private static final class Empreinte {
        private final MessageDigest digest;
        Empreinte(){try{digest=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}}
        void ajouter(Object... champs){for(Object o:champs){if(o==null){digest.update((byte)0);continue;}digest.update((byte)1);byte[] b=o.toString().getBytes(StandardCharsets.UTF_8);digest.update(ByteBuffer.allocate(4).putInt(b.length).array());digest.update(b);}}
        String finir(){return HexFormat.of().formatHex(digest.digest());}
    }
}
