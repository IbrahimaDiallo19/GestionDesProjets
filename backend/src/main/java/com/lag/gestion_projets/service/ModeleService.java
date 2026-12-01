package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.util.*;
import com.lag.gestion_projets.dto.*;
import com.lag.gestion_projets.entity.*;
import com.lag.gestion_projets.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly=true)
public class ModeleService {
    private final ProjetRepository projets;
    private final TacheRepository taches;
    private final ModeleRepository modeles;
    private final UtilisateurRepository utilisateurs;
    private final ProjetService projetService;

    public ModeleService(ProjetRepository projets,TacheRepository taches,ModeleRepository modeles,
            UtilisateurRepository utilisateurs,ProjetService projetService) {
        this.projets=projets; this.taches=taches; this.modeles=modeles;
        this.utilisateurs=utilisateurs; this.projetService=projetService;
    }
    public List<ModeleDto.Resume> lister(Authentication auth) {
        Utilisateur acteur=acteur(auth);
        return modeles.lister().stream().map(m -> new ModeleDto.Resume(m.getIdModele(),m.getCodeModele(),
            m.getNom(),m.getIdCreateur(),m.getPrenomCreateur(),m.getNomCreateur(),m.getNombreTaches(),
            admin(acteur) || Objects.equals(m.getIdCreateur(),acteur.getIdUtilisateur()))).toList();
    }
    public ModeleDto.Detail consulter(Integer id,Authentication auth) {
        Utilisateur acteur=acteur(auth);
        Projet modele=modele(id,false);
        List<ModeleDto.Tache> structure=ordonner(id,modeles.chargerStructure(id));
        return new ModeleDto.Detail(resume(modele,acteur,structure.size()),structure);
    }
    @Transactional
    public ModeleDto.Detail creer(ModeleDto.Creation demande,Authentication auth) {
        Utilisateur acteur=acteur(auth);
        if (demande==null || demande.idProjet()==null) throw erreur(HttpStatus.BAD_REQUEST,"Choisissez un projet source.");
        String nom=nom(demande.nom());
        Projet source=projets.verrouillerParIdProjet(demande.idProjet())
            .orElseThrow(() -> erreur(HttpStatus.NOT_FOUND,"Projet source introuvable."));
        if (Boolean.TRUE.equals(source.getEstTemplate())) throw erreur(HttpStatus.BAD_REQUEST,"Choisissez un projet, pas un modèle.");
        if (!autorise(source,acteur)) throw erreur(HttpStatus.FORBIDDEN,"Vous pouvez sauvegarder uniquement la structure de vos projets.");
        List<ModeleDto.Tache> structure=ordonner(source.getIdProjet(),modeles.chargerStructure(source.getIdProjet()));
        Projet modele=new Projet();
        modele.setCodeProjet(codeModele()); modele.setTitre(nom); modele.setEstTemplate(true);
        modele.setGestionnaire(acteur); modele.setDescription(null); modele.setHeuresEstimeesTotales(BigDecimal.ZERO);
        modele.setDateDebut(null); modele.setDateEcheance(null); modele.setStatutProjet("EN_ATTENTE");
        projets.saveAndFlush(modele);
        copier(structure,modele);
        return consulter(modele.getIdProjet(),auth);
    }
    @Transactional
    public ProjetDto.Reponse dupliquer(Integer id,ProjetDto.Enregistrement demande,Authentication auth) {
        acteur(auth);
        Projet modele=modele(id,true);
        List<ModeleDto.Tache> structure=ordonner(id,modeles.chargerStructure(modele.getIdProjet()));
        // La création habituelle valide le budget, les dates et le responsable, et génère un nouveau code.
        ProjetDto.Reponse reponse=projetService.creer(demande,auth);
        Projet nouveau=projets.findById(reponse.idProjet()).orElseThrow();
        copier(structure,nouveau);
        return reponse;
    }
    @Transactional
    public void supprimer(Integer id,ModeleDto.Suppression demande,Authentication auth) {
        Utilisateur acteur=acteur(auth); Projet modele=modele(id,true);
        if (!autorise(modele,acteur)) throw erreur(HttpStatus.FORBIDDEN,"Seuls le créateur du modèle et l'administrateur peuvent le supprimer.");
        if (demande==null || demande.confirmationNom()==null || !modele.getTitre().equals(demande.confirmationNom().strip()))
            throw erreur(HttpStatus.BAD_REQUEST,"Recopiez exactement le nom du modèle pour confirmer sa suppression.");
        // Protège aussi d'anciens modèles qui auraient reçu des données de travail par erreur.
        if (modeles.contientAffectations(id) || modeles.contientSaisies(id) || modeles.contientFeuilles(id))
            throw erreur(HttpStatus.CONFLICT,"Ce modèle contient des données de travail liées. Sa suppression est refusée.");
        List<ModeleDto.Tache> structure=ordonner(id,modeles.chargerStructure(id));
        // Suppression explicite des descendants avant leurs parents : aucune dépendance à la profondeur des cascades MySQL.
        for (int i=structure.size()-1;i>=0;i--) {
            if (modeles.supprimerTache(structure.get(i).idTache(),id)!=1)
                throw erreur(HttpStatus.CONFLICT,"La structure a changé. Actualisez avant de recommencer.");
        }
        projets.delete(modele); projets.flush();
    }
    private void copier(List<ModeleDto.Tache> structure,Projet destination) {
        Map<Integer,Tache> copies=new HashMap<>();
        for (ModeleDto.Tache origine:structure) {
            Tache copie=new Tache(); copie.setProjet(destination); copie.setNomTache(origine.nomTache());
            copie.setTacheParente(origine.idTacheParente()==null ? null : copies.get(origine.idTacheParente()));
            copie.setDescription(null); copie.setDateEcheance(null); copie.setHeuresEstimees(BigDecimal.ZERO);
            copie.setStatutTache("ACTIVE");
            copies.put(origine.idTache(),taches.save(copie));
        }
        taches.flush();
    }
    // Parcours itératif : ne consomme pas la pile Java selon la profondeur de la hiérarchie.
    private List<ModeleDto.Tache> ordonner(Integer idProjet,List<ModeleRepository.Noeud> lignes) {
        Map<Integer,ModeleRepository.Noeud> index=new LinkedHashMap<>();
        Map<Integer,List<Integer>> enfants=new HashMap<>(); List<Integer> racines=new ArrayList<>();
        for (var n:lignes) {
            if (n.getIdTache()==null || index.put(n.getIdTache(),n)!=null || n.getNomTache()==null) throw hierarchie();
        }
        for (var n:lignes) {
            if (n.getIdTacheParente()==null) racines.add(n.getIdTache());
            else {
                if (!index.containsKey(n.getIdTacheParente()) || !Objects.equals(idProjet,n.getIdProjetParent())) throw hierarchie();
                enfants.computeIfAbsent(n.getIdTacheParente(),k->new ArrayList<>()).add(n.getIdTache());
            }
        }
        record Niveau(Integer id,int niveau) {}
        ArrayDeque<Niveau> pile=new ArrayDeque<>();
        for (int i=racines.size()-1;i>=0;i--) pile.push(new Niveau(racines.get(i),1));
        List<ModeleDto.Tache> resultat=new ArrayList<>();
        while (!pile.isEmpty()) {
            Niveau courant=pile.pop(); var n=index.get(courant.id());
            resultat.add(new ModeleDto.Tache(n.getIdTache(),n.getIdTacheParente(),n.getNomTache(),courant.niveau()));
            var sousTaches=enfants.getOrDefault(n.getIdTache(),List.of());
            for (int i=sousTaches.size()-1;i>=0;i--) pile.push(new Niveau(sousTaches.get(i),courant.niveau()+1));
        }
        if (resultat.size()!=lignes.size()) throw hierarchie();
        return resultat;
    }
    private Projet modele(Integer id,boolean verrouiller) {
        Projet p=(verrouiller ? projets.verrouillerParIdProjet(id) : projets.findById(id))
            .orElseThrow(() -> erreur(HttpStatus.NOT_FOUND,"Modèle introuvable."));
        if (!Boolean.TRUE.equals(p.getEstTemplate())) throw erreur(HttpStatus.NOT_FOUND,"Modèle introuvable.");
        return p;
    }
    private ModeleDto.Resume resume(Projet modele,Utilisateur acteur,long nombre) {
        Utilisateur createur=modele.getGestionnaire();
        return new ModeleDto.Resume(modele.getIdProjet(),modele.getCodeProjet(),modele.getTitre(),
            createur.getIdUtilisateur(),createur.getPrenom(),createur.getNom(),nombre,autorise(modele,acteur));
    }
    private Utilisateur acteur(Authentication auth) {
        if (auth==null || !auth.isAuthenticated()) throw erreur(HttpStatus.UNAUTHORIZED,"Reconnectez-vous.");
        Utilisateur u=utilisateurs.findByCourriel(auth.getName()).orElseThrow(() -> erreur(HttpStatus.UNAUTHORIZED,"Compte introuvable."));
        if (!Boolean.TRUE.equals(u.getEstActif()) || u.getRole()==null
                || !Set.of("ADMIN","GESTIONNAIRE").contains(u.getRole().getCodeRole()))
            throw erreur(HttpStatus.FORBIDDEN,"Les modèles sont réservés aux gestionnaires et administrateurs.");
        return u;
    }
    private boolean admin(Utilisateur u) { return "ADMIN".equals(u.getRole().getCodeRole()); }
    private boolean autorise(Projet p,Utilisateur u) { return admin(u) || Objects.equals(p.getGestionnaire().getIdUtilisateur(),u.getIdUtilisateur()); }
    private String codeModele() {
        String code;
        do { code="MOD-"+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(Locale.ROOT); }
        while (projets.existsByCodeProjet(code));
        return code;
    }
    private String nom(String valeur) {
        if (valeur==null || valeur.isBlank()) throw erreur(HttpStatus.BAD_REQUEST,"Le nom du modèle est obligatoire.");
        String nom=valeur.strip();
        if (nom.codePointCount(0,nom.length())>100) throw erreur(HttpStatus.BAD_REQUEST,"Le nom accepte au maximum 100 caractères.");
        return nom;
    }
    private ResponseStatusException hierarchie() { return erreur(HttpStatus.CONFLICT,"Hiérarchie incohérente : vérifiez les liens entre les tâches du projet."); }
    private ResponseStatusException erreur(HttpStatus statut,String message) { return new ResponseStatusException(statut,message); }
}
