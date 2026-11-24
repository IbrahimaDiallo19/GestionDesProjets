package com.lag.gestion_projets.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.AffectationTacheDto;
import com.lag.gestion_projets.dto.ProjetDto;
import com.lag.gestion_projets.entity.AffectationTache;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.AffectationTacheRepository;
import com.lag.gestion_projets.repository.ProjetRepository;
import com.lag.gestion_projets.repository.TacheRepository;
import com.lag.gestion_projets.repository.UtilisateurRepository;

@Service
@Transactional(readOnly = true)
public class AffectationTacheService {

    private final AffectationTacheRepository affectationRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final ProjetRepository projetRepository;
    private final TacheRepository tacheRepository;
    private final ProjetService projetService;

    public AffectationTacheService(
            AffectationTacheRepository affectationRepository,
            UtilisateurRepository utilisateurRepository,
            ProjetRepository projetRepository,
            TacheRepository tacheRepository,
            ProjetService projetService) {

        this.affectationRepository = affectationRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.projetRepository = projetRepository;
        this.tacheRepository = tacheRepository;
        this.projetService = projetService;
    }

    public List<AffectationTacheDto.Employe> employesDisponibles(
            Integer idProjet,
            Authentication authentication) {

        verifierDroitModification(idProjet, authentication);

        List<Utilisateur> employes = utilisateurRepository
            .findByRole_CodeRoleAndEstActifTrueOrderByPrenomAscNomAsc(
                "EMPLOYE"
            );

        return convertir(employes);
    }

    public List<AffectationTacheDto.Employe> lister(
            Integer idProjet,
            Integer idTache,
            Authentication authentication) {

        // Les gestionnaires autorisés à consulter le projet
        // peuvent aussi consulter ses affectations.
        projetService.consulter(idProjet, authentication);

        verifierTache(idProjet, idTache);

        List<Integer> ids = affectationRepository
            .findByIdTache(idTache)
            .stream()
            .map(AffectationTache::getIdEmploye)
            .toList();

        if (ids.isEmpty()) {
            return List.of();
        }

        return convertir(
            utilisateurRepository.findAllById(ids)
        );
    }

    @Transactional
    public List<AffectationTacheDto.Employe> enregistrer(
            Integer idProjet,
            Integer idTache,
            AffectationTacheDto.Enregistrement donnees,
            Authentication authentication) {

        verifierDroitModification(idProjet, authentication);

        // Même verrou que les modifications de tâches :
        // les écritures du projet sont exécutées à tour de rôle.
        projetRepository.verrouillerParIdProjet(idProjet)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Projet introuvable."
            ));

        verifierDroitModification(idProjet, authentication);
        verifierTache(idProjet, idTache);

        if (donnees == null || donnees.idEmployes() == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La liste des employés est obligatoire. "
                    + "Utilise une liste vide pour retirer les affectations."
            );
        }

        Set<Integer> idsDemandes = new LinkedHashSet<>();

        for (Integer id : donnees.idEmployes()) {
            if (id == null || id <= 0) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Un identifiant d'employé est invalide."
                );
            }

            if (!idsDemandes.add(id)) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Un employé apparaît plusieurs fois dans la sélection."
                );
            }
        }

        List<Utilisateur> employes = idsDemandes.isEmpty()
            ? List.of()
            : utilisateurRepository.findAllById(idsDemandes);

        if (employes.size() != idsDemandes.size()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Un des employés sélectionnés n'existe plus."
            );
        }

        // Toute la sélection est vérifiée avant de modifier la base.
        for (Utilisateur employe : employes) {
            boolean roleEmploye = employe.getRole() != null
                && "EMPLOYE".equals(
                    employe.getRole().getCodeRole()
                );

            if (!roleEmploye
                    || !Boolean.TRUE.equals(employe.getEstActif())) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Les comptes sélectionnés doivent être "
                        + "des employés actifs."
                );
            }
        }

        List<AffectationTache> existantes =
            affectationRepository.findByIdTache(idTache);

        Set<Integer> idsExistants = new HashSet<>();
        List<AffectationTache> aRetirer = new ArrayList<>();

        for (AffectationTache affectation : existantes) {
            Integer idEmploye = affectation.getIdEmploye();
            idsExistants.add(idEmploye);

            if (!idsDemandes.contains(idEmploye)) {
                aRetirer.add(affectation);
            }
        }

        List<AffectationTache> aAjouter = new ArrayList<>();

        for (Integer idEmploye : idsDemandes) {
            if (!idsExistants.contains(idEmploye)) {
                aAjouter.add(
                    new AffectationTache(idTache, idEmploye)
                );
            }
        }

        affectationRepository.deleteAll(aRetirer);
        affectationRepository.saveAll(aAjouter);
        affectationRepository.flush();

        return convertir(employes);
    }

    private void verifierDroitModification(
            Integer idProjet,
            Authentication authentication) {

        ProjetDto.Reponse projet =
            projetService.consulter(idProjet, authentication);

        if (!projet.modifiable()) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Tu ne peux pas modifier les affectations "
                    + "du projet d'un autre gestionnaire."
            );
        }
    }

    private void verifierTache(
            Integer idProjet,
            Integer idTache) {

        tacheRepository
            .findByIdTacheAndProjet_IdProjet(idTache, idProjet)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Tâche introuvable dans ce projet."
            ));
    }

    private List<AffectationTacheDto.Employe> convertir(
            List<Utilisateur> utilisateurs) {

        Comparator<Utilisateur> ordre = Comparator
            .comparing(
                Utilisateur::getPrenom,
                String.CASE_INSENSITIVE_ORDER
            )
            .thenComparing(
                Utilisateur::getNom,
                String.CASE_INSENSITIVE_ORDER
            )
            .thenComparing(Utilisateur::getIdUtilisateur);

        return utilisateurs.stream()
            .sorted(ordre)
            .map(utilisateur -> new AffectationTacheDto.Employe(
                utilisateur.getIdUtilisateur(),
                utilisateur.getPrenom(),
                utilisateur.getNom(),
                utilisateur.getCourriel(),
                Boolean.TRUE.equals(utilisateur.getEstActif())
            ))
            .toList();
    }
}