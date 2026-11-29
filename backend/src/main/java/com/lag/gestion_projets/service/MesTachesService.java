package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.MesTachesDto;
import com.lag.gestion_projets.entity.Tache;
import com.lag.gestion_projets.entity.Utilisateur;
import com.lag.gestion_projets.repository.MesTachesRepository;
import com.lag.gestion_projets.repository.UtilisateurRepository;

@Service
@Transactional(readOnly = true)
public class MesTachesService {

    private final MesTachesRepository repository;
    private final UtilisateurRepository utilisateurRepository;

    public MesTachesService(
            MesTachesRepository repository,
            UtilisateurRepository utilisateurRepository) {

        this.repository = repository;
        this.utilisateurRepository = utilisateurRepository;
    }

    public List<MesTachesDto.Reponse> lister(
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);

        List<Tache> affectees =
            repository.trouverTachesAffectees(
                employe.getIdUtilisateur()
            );

        if (affectees.isEmpty()) {
            return List.of();
        }

        Set<Integer> projets = affectees.stream()
            .map(tache -> tache.getProjet().getIdProjet())
            .collect(Collectors.toSet());

        Calcul calcul = calculer(
            repository.chargerStructure(projets)
        );

        LocalDate aujourdHui = LocalDate.now(
            ZoneId.of("America/Toronto")
        );

        // Seules les tâches affectées sont renvoyées à l'employé.
        return affectees.stream()
            .map(tache ->
                reponse(tache, calcul, aujourdHui)
            )
            .toList();
    }

    public MesTachesDto.Reponse consulter(
            Integer idTache,
            Authentication authentication) {

        Utilisateur employe = employeConnecte(authentication);

        Tache tache = repository.trouverTacheAffectee(
            idTache,
            employe.getIdUtilisateur()
        ).orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Tâche introuvable ou non affectée à votre compte."
            )
        );

        Calcul calcul = calculer(
            repository.chargerStructure(
                Set.of(tache.getProjet().getIdProjet())
            )
        );

        return reponse(
            tache,
            calcul,
            LocalDate.now(ZoneId.of("America/Toronto"))
        );
    }

    private Utilisateur employeConnecte(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Connexion requise."
            );
        }

        boolean autorise =
            authentication.getAuthorities().stream()
                .anyMatch(autorite ->
                    "ROLE_EMPLOYE".equals(
                        autorite.getAuthority()
                    )
                );

        if (!autorise) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Accès réservé à l'espace employé."
            );
        }

        Utilisateur employe = utilisateurRepository
            .findByCourriel(authentication.getName())
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Compte introuvable."
                )
            );

        if (!Boolean.TRUE.equals(employe.getEstActif())
                || employe.getRole() == null
                || !"EMPLOYE".equals(
                    employe.getRole().getCodeRole()
                )) {

            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Le compte doit être un employé actif. Reconnectez-vous."
            );
        }

        return employe;
    }

    private record Calcul(
        Map<Integer, BigDecimal> heures,
        Set<Integer> parents
    ) {
    }

    private Calcul calculer(
            List<MesTachesRepository.Noeud> structure) {

        Map<Integer, MesTachesRepository.Noeud> index =
            new HashMap<>();

        Map<Integer, Integer> enfantsRestants =
            new HashMap<>();

        Map<Integer, BigDecimal> heures =
            new HashMap<>();

        Set<Integer> parents = new HashSet<>();

        for (var noeud : structure) {
            if (index.put(
                    noeud.getIdTache(),
                    noeud
                ) != null) {

                throw hierarchieInvalide();
            }
        }

        for (var noeud : structure) {
            Integer idParent =
                noeud.getIdTacheParente();

            if (idParent == null) {
                continue;
            }

            var parent = index.get(idParent);

            if (parent == null
                    || !parent.getIdProjet().equals(
                        noeud.getIdProjet()
                    )) {

                throw hierarchieInvalide();
            }

            parents.add(idParent);

            enfantsRestants.merge(
                idParent,
                1,
                Integer::sum
            );
        }

        ArrayDeque<Integer> file =
            new ArrayDeque<>();

        for (var noeud : structure) {
            Integer id = noeud.getIdTache();

            if (parents.contains(id)) {
                heures.put(id, BigDecimal.ZERO);

            } else {
                BigDecimal estimation =
                    noeud.getHeuresEstimees();

                heures.put(
                    id,
                    estimation == null
                        ? BigDecimal.ZERO
                        : estimation
                );

                file.addLast(id);
            }
        }

        int traites = 0;

        while (!file.isEmpty()) {
            Integer id = file.removeFirst();
            traites++;

            Integer parent = index.get(id)
                .getIdTacheParente();

            if (parent != null) {
                heures.put(
                    parent,
                    heures.get(parent).add(
                        heures.get(id)
                    )
                );

                int restants =
                    enfantsRestants.get(parent) - 1;

                enfantsRestants.put(
                    parent,
                    restants
                );

                if (restants == 0) {
                    file.addLast(parent);
                }
            }
        }

        if (traites != structure.size()) {
            throw hierarchieInvalide();
        }

        return new Calcul(heures, parents);
    }

    private ResponseStatusException hierarchieInvalide() {
        return new ResponseStatusException(
            HttpStatus.CONFLICT,
            "La hiérarchie des tâches est incohérente. Contactez le gestionnaire."
        );
    }

    private MesTachesDto.Reponse reponse(
            Tache tache,
            Calcul calcul,
            LocalDate aujourdHui) {

        if (!calcul.heures().containsKey(
                tache.getIdTache()
            )) {

            throw hierarchieInvalide();
        }

        var projet = tache.getProjet();

        boolean retard =
            tache.getDateEcheance() != null
            && tache.getDateEcheance()
                .isBefore(aujourdHui)
            && !"TERMINEE".equals(
                tache.getStatutTache()
            );

        return new MesTachesDto.Reponse(
            tache.getIdTache(),
            projet.getIdProjet(),
            projet.getCodeProjet(),
            projet.getTitre(),
            tache.getNomTache(),
            tache.getDescription(),
            tache.getStatutTache(),
            calcul.heures().get(
                tache.getIdTache()
            ),
            tache.getDateEcheance(),
            !calcul.parents().contains(
                tache.getIdTache()
            ),
            retard
        );
    }
}