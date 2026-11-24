package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.KanbanDto;
import com.lag.gestion_projets.dto.TacheDto;
import com.lag.gestion_projets.repository.KanbanRepository;
import com.lag.gestion_projets.repository.ProjetRepository;

@Service
@Transactional(readOnly = true)
public class KanbanService {

    private static final Set<String> STATUTS = Set.of(
        "ACTIVE",
        "EN_ATTENTE",
        "EN_REVISION",
        "TERMINEE"
    );

    private final ProjetService projetService;
    private final TacheService tacheService;
    private final ProjetRepository projetRepository;
    private final KanbanRepository repository;

    public KanbanService(
            ProjetService projetService,
            TacheService tacheService,
            ProjetRepository projetRepository,
            KanbanRepository repository) {

        this.projetService = projetService;
        this.tacheService = tacheService;
        this.projetRepository = projetRepository;
        this.repository = repository;
    }

    public KanbanDto.Tableau consulter(
            Integer idProjet,
            Authentication authentication) {

        var projet = projetService.consulter(
            idProjet,
            authentication
        );

        List<TacheDto.Reponse> taches =
            tacheService.lister(idProjet, authentication);

        Map<Integer, TacheDto.Reponse> index =
            new HashMap<>();

        Map<Integer, Integer> restants =
            new HashMap<>();

        Map<Integer, Integer> finales =
            new HashMap<>();

        Map<Integer, Integer> terminees =
            new HashMap<>();

        for (var tache : taches) {
            if (index.put(tache.idTache(), tache) != null) {
                throw hierarchieInvalide();
            }
        }

        for (var tache : taches) {
            Integer parent = tache.idTacheParente();

            if (parent == null) {
                continue;
            }

            if (!index.containsKey(parent)) {
                throw hierarchieInvalide();
            }

            restants.merge(parent, 1, Integer::sum);
        }

        ArrayDeque<Integer> file = new ArrayDeque<>();

        int totalFinales = 0;
        int totalTerminees = 0;
        BigDecimal totalHeures = BigDecimal.ZERO;

        for (var tache : taches) {
            boolean feuille =
                !restants.containsKey(tache.idTache());

            if (feuille != tache.tacheFinale()) {
                throw hierarchieInvalide();
            }

            int terminee =
                feuille && "TERMINEE".equals(tache.statutTache())
                    ? 1
                    : 0;

            finales.put(
                tache.idTache(),
                feuille ? 1 : 0
            );

            terminees.put(
                tache.idTache(),
                terminee
            );

            if (feuille) {
                file.addLast(tache.idTache());
                totalFinales++;
                totalTerminees += terminee;

                totalHeures = totalHeures.add(
                    tache.heuresEstimees()
                );
            }
        }

        int traites = 0;

        while (!file.isEmpty()) {
            Integer id = file.removeFirst();
            traites++;

            Integer parent =
                index.get(id).idTacheParente();

            if (parent != null) {
                finales.merge(
                    parent,
                    finales.get(id),
                    Integer::sum
                );

                terminees.merge(
                    parent,
                    terminees.get(id),
                    Integer::sum
                );

                int nombre = restants.get(parent) - 1;
                restants.put(parent, nombre);

                if (nombre == 0) {
                    file.addLast(parent);
                }
            }
        }

        if (traites != taches.size()) {
            throw hierarchieInvalide();
        }

        Map<Integer, List<KanbanDto.Employe>> affectations =
            new HashMap<>();

        for (var lien : repository.trouverAffectations(idProjet)) {
            if (!index.containsKey(lien.getIdTache())) {
                continue;
            }

            affectations.computeIfAbsent(
                lien.getIdTache(),
                id -> new ArrayList<>()
            ).add(
                new KanbanDto.Employe(
                    lien.getIdUtilisateur(),
                    lien.getPrenom(),
                    lien.getNom(),
                    Boolean.TRUE.equals(lien.getEstActif())
                )
            );
        }

        LocalDate aujourdHui = LocalDate.now(
            ZoneId.of("America/Toronto")
        );

        List<KanbanDto.Carte> cartes =
            new ArrayList<>();

        for (var tache : taches) {
            boolean retard =
                tache.dateEcheance() != null
                && tache.dateEcheance().isBefore(aujourdHui)
                && !"TERMINEE".equals(tache.statutTache());

            cartes.add(
                new KanbanDto.Carte(
                    tache.idTache(),
                    tache.idTacheParente(),
                    tache.nomTache(),
                    tache.description(),
                    tache.statutTache(),
                    tache.heuresEstimees(),
                    tache.dateEcheance(),
                    tache.tacheFinale(),
                    projet.modifiable() && tache.modifiable(),
                    retard,
                    finales.get(tache.idTache()),
                    terminees.get(tache.idTache()),
                    pourcentage(
                        terminees.get(tache.idTache()),
                        finales.get(tache.idTache())
                    ),
                    List.copyOf(
                        affectations.getOrDefault(
                            tache.idTache(),
                            List.of()
                        )
                    )
                )
            );
        }

        return new KanbanDto.Tableau(
            projet,
            List.copyOf(cartes),
            totalFinales,
            totalTerminees,
            pourcentage(totalTerminees, totalFinales),
            totalHeures
        );
    }

    @Transactional
    public KanbanDto.Tableau changerStatut(
            Integer idProjet,
            Integer idTache,
            KanbanDto.ChangementStatut donnees,
            Authentication authentication) {

        projetRepository.verrouillerParIdProjet(idProjet)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Projet introuvable."
                )
            );

        var projet = projetService.consulter(
            idProjet,
            authentication
        );

        if (!projet.modifiable()) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Ce projet est en lecture seule."
            );
        }

        if (donnees == null
                || donnees.statutTache() == null
                || donnees.statutAttendu() == null
                || !STATUTS.contains(donnees.statutTache())
                || !STATUTS.contains(donnees.statutAttendu())) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Statut invalide."
            );
        }

        var actuelle = tacheService.consulter(
            idProjet,
            idTache,
            authentication
        );

        if (!actuelle.modifiable()) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Modification refusée."
            );
        }

        if (!actuelle.statutTache().equals(
                donnees.statutAttendu()
            )) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Le statut a changé. Actualisez le Kanban avant de réessayer."
            );
        }

        // Les propriétés sont reprises depuis la base sous verrou.
        // Les affectations sont conservées.
        tacheService.modifier(
            idProjet,
            idTache,
            new TacheDto.Modification(
                actuelle.nomTache(),
                actuelle.description(),
                donnees.statutTache(),
                actuelle.tacheFinale()
                    ? actuelle.heuresEstimees()
                    : null,
                actuelle.dateEcheance(),
                donnees.confirmerFermeture()
            ),
            authentication
        );

        return consulter(idProjet, authentication);
    }

    private BigDecimal pourcentage(
            int terminees,
            int finales) {

        return finales == 0
            ? null
            : BigDecimal.valueOf(terminees)
                .multiply(BigDecimal.valueOf(100))
                .divide(
                    BigDecimal.valueOf(finales),
                    1,
                    RoundingMode.HALF_UP
                );
    }

    private ResponseStatusException hierarchieInvalide() {
        return new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Hiérarchie des tâches invalide. Actualisez la page."
        );
    }
}