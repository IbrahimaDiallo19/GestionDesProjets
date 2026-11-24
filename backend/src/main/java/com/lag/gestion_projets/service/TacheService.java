package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lag.gestion_projets.dto.ProjetDto;
import com.lag.gestion_projets.dto.TacheDto;
import com.lag.gestion_projets.entity.Projet;
import com.lag.gestion_projets.entity.Tache;
import com.lag.gestion_projets.repository.ProjetRepository;
import com.lag.gestion_projets.repository.TacheRepository;

@Service
@Transactional(readOnly = true)
public class TacheService {

    private static final Set<String> STATUTS = Set.of(
        "ACTIVE", "EN_ATTENTE", "EN_REVISION", "TERMINEE"
    );

    private static final BigDecimal HEURES_MAXIMALES =
        new BigDecimal("9999.99");

    private final TacheRepository tacheRepository;
    private final ProjetRepository projetRepository;
    private final ProjetService projetService;

    public TacheService(
            TacheRepository tacheRepository,
            ProjetRepository projetRepository,
            ProjetService projetService) {

        this.tacheRepository = tacheRepository;
        this.projetRepository = projetRepository;
        this.projetService = projetService;
    }

    public List<TacheDto.Reponse> lister(
            Integer idProjet,
            Authentication authentication) {

        ProjetDto.Reponse projet =
            projetService.consulter(idProjet, authentication);

        List<Tache> taches = chargerTaches(idProjet);
        Calcul calcul = calculerEstimations(taches);

        return taches.stream()
            .map(tache -> versReponse(
                tache, calcul, projet.modifiable()
            ))
            .toList();
    }

    public TacheDto.Reponse consulter(
            Integer idProjet,
            Integer idTache,
            Authentication authentication) {

        return lister(idProjet, authentication).stream()
            .filter(tache ->
                Objects.equals(tache.idTache(), idTache)
            )
            .findFirst()
            .orElseThrow(() -> erreur(
                HttpStatus.NOT_FOUND,
                "Tâche introuvable dans ce projet."
            ));
    }

    @Transactional
    public TacheDto.Reponse creer(
            Integer idProjet,
            TacheDto.Creation donnees,
            Authentication authentication) {

        Projet projet = autoriserEcriture(
            idProjet, authentication
        );

        if (donnees == null) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Les informations de la tâche sont obligatoires."
            );
        }

        List<Tache> liste = chargerTaches(idProjet);

        // Vérifie aussi la cohérence de la hiérarchie existante.
        calculerEstimations(liste);

        Tache parent = null;

        if (donnees.idTacheParente() != null) {
            parent = liste.stream()
                .filter(tache -> Objects.equals(
                    tache.getIdTache(),
                    donnees.idTacheParente()
                ))
                .findFirst()
                .orElseThrow(() -> erreur(
                    HttpStatus.BAD_REQUEST,
                    "La tâche parente doit appartenir au même projet."
                ));
        }

        verifierAncetresOuverts(parent, liste);

        verifierEcheance(
            donnees.dateEcheance(),
            projet,
            parent,
            liste
        );

        String statut = donnees.statutTache();

        if (statut == null || statut.isBlank()) {
            statut = "ACTIVE";
        }

        Tache tache = new Tache();
        tache.setProjet(projet);
        tache.setTacheParente(parent);

        renseigner(
            tache,
            donnees.nomTache(),
            donnees.description(),
            statut,
            donnees.heuresEstimees(),
            donnees.dateEcheance(),
            true
        );

        Tache enregistree = tacheRepository.saveAndFlush(tache);
        List<Tache> actualisees = chargerTaches(idProjet);

        return versReponse(
            enregistree,
            calculerEstimations(actualisees),
            true
        );
    }

    @Transactional
    public TacheDto.Reponse modifier(
            Integer idProjet,
            Integer idTache,
            TacheDto.Modification donnees,
            Authentication authentication) {

        Projet projet = autoriserEcriture(
            idProjet, authentication
        );

        if (donnees == null) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Les informations de la tâche sont obligatoires."
            );
        }

        List<Tache> liste = chargerTaches(idProjet);
        Calcul calcul = calculerEstimations(liste);

        Tache tache = liste.stream()
            .filter(element ->
                Objects.equals(element.getIdTache(), idTache)
            )
            .findFirst()
            .orElseThrow(() -> erreur(
                HttpStatus.NOT_FOUND,
                "Tâche introuvable dans ce projet."
            ));

        verifierStatut(donnees.statutTache());

        boolean finale = !calcul.parents().contains(idTache);

        if (!finale && donnees.heuresEstimees() != null) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "L'estimation d'une tâche parente est calculée depuis ses tâches finales."
            );
        }

        // Une nouvelle échéance respecte les règles actuelles.
        // Une ancienne échéance inchangée peut être conservée.
        if (!Objects.equals(
                tache.getDateEcheance(),
                donnees.dateEcheance())) {

            verifierEcheance(
                donnees.dateEcheance(),
                projet,
                tache.getTacheParente(),
                liste
            );

            if (donnees.dateEcheance() != null) {
                for (Tache enfant : descendants(idTache, liste)) {
                    LocalDate dateEnfant =
                        enfant.getDateEcheance();

                    if (dateEnfant != null &&
                            dateEnfant.isAfter(
                                donnees.dateEcheance())) {

                        throw erreur(
                            HttpStatus.BAD_REQUEST,
                            "La sous-tâche « " +
                            enfant.getNomTache() +
                            " » expire le " + dateEnfant +
                            ". Corrigez son échéance avant de raccourcir celle du parent."
                        );
                    }
                }
            }
        }

        boolean fermeture =
            "TERMINEE".equals(donnees.statutTache()) &&
            !"TERMINEE".equals(tache.getStatutTache());

        if (!finale && fermeture) {
            List<Tache> finales = descendants(idTache, liste)
                .stream()
                .filter(enfant ->
                    !calcul.parents().contains(
                        enfant.getIdTache()
                    )
                )
                .toList();

            if (finales.isEmpty() ||
                    finales.stream().anyMatch(enfant ->
                        !"TERMINEE".equals(
                            enfant.getStatutTache()))) {

                throw erreur(
                    HttpStatus.CONFLICT,
                    "Toutes les tâches finales de cette branche doivent être terminées avant de fermer le parent."
                );
            }

            if (!donnees.confirmerFermeture()) {
                throw erreur(
                    HttpStatus.CONFLICT,
                    "La fermeture de la tâche parente doit être confirmée."
                );
            }
        }

        boolean reouverture =
            "TERMINEE".equals(tache.getStatutTache()) &&
            !"TERMINEE".equals(donnees.statutTache());

        if (reouverture) {
            verifierAncetresOuverts(
                tache.getTacheParente(), liste
            );
        }

        renseigner(
            tache,
            donnees.nomTache(),
            donnees.description(),
            donnees.statutTache(),
            donnees.heuresEstimees(),
            donnees.dateEcheance(),
            finale
        );

        tacheRepository.saveAndFlush(tache);

        return versReponse(
            tache,
            calculerEstimations(liste),
            true
        );
    }

    private Projet autoriserEcriture(
            Integer idProjet,
            Authentication authentication) {

        Projet projet = projetRepository
            .verrouillerParIdProjet(idProjet)
            .orElseThrow(() -> erreur(
                HttpStatus.NOT_FOUND,
                "Projet introuvable."
            ));

        ProjetDto.Reponse informations =
            projetService.consulter(idProjet, authentication);

        if (!informations.modifiable()) {
            throw erreur(
                HttpStatus.FORBIDDEN,
                "Ce projet est consultable en lecture seule."
            );
        }

        return projet;
    }

    private void renseigner(
            Tache tache,
            String nom,
            String description,
            String statut,
            BigDecimal heures,
            LocalDate echeance,
            boolean finale) {

        if (nom == null || nom.isBlank()) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Le nom de la tâche est obligatoire."
            );
        }

        nom = nom.strip();

        if (nom.codePointCount(0, nom.length()) > 100) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Le nom dépasse 100 caractères."
            );
        }

        verifierStatut(statut);

        if (description != null &&
                description.getBytes(StandardCharsets.UTF_8).length
                    > 65535) {

            throw erreur(
                HttpStatus.BAD_REQUEST,
                "La description est trop longue."
            );
        }

        if (finale) {
            BigDecimal estimation =
                heures == null ? BigDecimal.ZERO : heures;

            if (estimation.signum() < 0 ||
                    estimation.compareTo(HEURES_MAXIMALES) > 0) {

                throw erreur(
                    HttpStatus.BAD_REQUEST,
                    "L'estimation doit être comprise entre 0 et 9999,99 heures."
                );
            }

            try {
                tache.setHeuresEstimees(
                    estimation.setScale(
                        2, RoundingMode.UNNECESSARY
                    )
                );
            } catch (ArithmeticException exception) {
                throw erreur(
                    HttpStatus.BAD_REQUEST,
                    "L'estimation accepte au maximum deux décimales."
                );
            }
        }

        tache.setNomTache(nom);
        tache.setDescription(description);
        tache.setStatutTache(statut);
        tache.setDateEcheance(echeance);
    }

    private void verifierStatut(String statut) {
        if (statut == null || !STATUTS.contains(statut)) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Le statut doit être ACTIVE, EN_ATTENTE, EN_REVISION ou TERMINEE."
            );
        }
    }

    private List<Tache> chargerTaches(Integer idProjet) {
        return tacheRepository
            .findByProjet_IdProjetOrderByIdTacheAsc(idProjet);
    }

    private Map<Integer, Tache> indexer(List<Tache> liste) {
        Map<Integer, Tache> index = new HashMap<>();

        for (Tache tache : liste) {
            index.put(tache.getIdTache(), tache);
        }

        return index;
    }

    private void verifierAncetresOuverts(
            Tache parent,
            List<Tache> liste) {

        Map<Integer, Tache> index = indexer(liste);
        Set<Integer> visites = new HashSet<>();

        Integer id = parent == null
            ? null
            : parent.getIdTache();

        while (id != null) {
            if (!visites.add(id) || !index.containsKey(id)) {
                throw erreur(
                    HttpStatus.CONFLICT,
                    "La hiérarchie des tâches est invalide."
                );
            }

            Tache ancetre = index.get(id);

            if ("TERMINEE".equals(ancetre.getStatutTache())) {
                throw erreur(
                    HttpStatus.CONFLICT,
                    "Rouvrez d'abord la tâche parente « " +
                    ancetre.getNomTache() + " »."
                );
            }

            id = idParent(ancetre);
        }
    }

    private void verifierEcheance(
            LocalDate echeance,
            Projet projet,
            Tache parent,
            List<Tache> liste) {

        if (echeance == null) return;

        if (echeance.getYear() < 1000 ||
                echeance.getYear() > 9999) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "L'année doit être comprise entre 1000 et 9999."
            );
        }

        LocalDate aujourdHui = LocalDate.now(
            ZoneId.of("America/Toronto")
        );

        if (echeance.isBefore(aujourdHui)) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "Une nouvelle échéance ne peut pas être antérieure à aujourd'hui."
            );
        }

        LocalDate limite = projet.getDateEcheance();
        Map<Integer, Tache> index = indexer(liste);
        Set<Integer> visites = new HashSet<>();

        Integer id = parent == null
            ? null
            : parent.getIdTache();

        while (id != null) {
            if (!visites.add(id) || !index.containsKey(id)) {
                throw erreur(
                    HttpStatus.CONFLICT,
                    "La hiérarchie des tâches est invalide."
                );
            }

            Tache ancetre = index.get(id);
            LocalDate dateParent = ancetre.getDateEcheance();

            if (dateParent != null &&
                    (limite == null ||
                        dateParent.isBefore(limite))) {
                limite = dateParent;
            }

            id = idParent(ancetre);
        }

        if (limite != null && echeance.isAfter(limite)) {
            throw erreur(
                HttpStatus.BAD_REQUEST,
                "L'échéance ne peut pas dépasser le " +
                limite + ", compte tenu du projet et des parents."
            );
        }
    }

    private List<Tache> descendants(
            Integer idTache,
            List<Tache> liste) {

        Map<Integer, List<Tache>> enfants = new HashMap<>();

        for (Tache tache : liste) {
            Integer parent = idParent(tache);

            if (parent != null) {
                enfants.computeIfAbsent(
                    parent, cle -> new ArrayList<>()
                ).add(tache);
            }
        }

        ArrayDeque<Tache> pile = new ArrayDeque<>(
            enfants.getOrDefault(idTache, List.of())
        );

        List<Tache> resultat = new ArrayList<>();
        Set<Integer> visites = new HashSet<>();
        visites.add(idTache);

        while (!pile.isEmpty()) {
            Tache tache = pile.removeLast();

            if (!visites.add(tache.getIdTache())) {
                throw erreur(
                    HttpStatus.CONFLICT,
                    "Une boucle existe dans la hiérarchie."
                );
            }

            resultat.add(tache);

            pile.addAll(enfants.getOrDefault(
                tache.getIdTache(), List.of()
            ));
        }

        return resultat;
    }

    private Calcul calculerEstimations(List<Tache> liste) {
        Map<Integer, Tache> index = indexer(liste);
        Map<Integer, Integer> restants = new HashMap<>();
        Map<Integer, BigDecimal> estimations = new HashMap<>();
        Set<Integer> parents = new HashSet<>();

        for (Tache tache : liste) {
            restants.put(tache.getIdTache(), 0);
        }

        for (Tache tache : liste) {
            Integer parent = idParent(tache);

            if (parent == null) continue;

            if (!index.containsKey(parent)) {
                throw erreur(
                    HttpStatus.CONFLICT,
                    "Une tâche parente est extérieure au projet."
                );
            }

            parents.add(parent);
            restants.merge(parent, 1, Integer::sum);
        }

        ArrayDeque<Integer> file = new ArrayDeque<>();

        for (Tache tache : liste) {
            Integer id = tache.getIdTache();
            boolean finale = restants.get(id) == 0;

            estimations.put(
                id,
                finale && tache.getHeuresEstimees() != null
                    ? tache.getHeuresEstimees()
                    : BigDecimal.ZERO
            );

            if (finale) file.addLast(id);
        }

        int nombreTraite = 0;

        while (!file.isEmpty()) {
            Integer id = file.removeFirst();
            nombreTraite++;

            Integer parent = idParent(index.get(id));

            if (parent == null) continue;

            estimations.merge(
                parent, estimations.get(id), BigDecimal::add
            );

            int restant = restants.merge(
                parent, -1, Integer::sum
            );

            if (restant == 0) file.addLast(parent);
        }

        if (nombreTraite != liste.size()) {
            throw erreur(
                HttpStatus.CONFLICT,
                "Une boucle existe dans la hiérarchie."
            );
        }

        return new Calcul(estimations, parents);
    }

    private Integer idParent(Tache tache) {
        return tache.getTacheParente() == null
            ? null
            : tache.getTacheParente().getIdTache();
    }

    private TacheDto.Reponse versReponse(
            Tache tache,
            Calcul calcul,
            boolean modifiable) {

        return new TacheDto.Reponse(
            tache.getIdTache(),
            tache.getProjet().getIdProjet(),
            idParent(tache),
            tache.getNomTache(),
            tache.getDescription(),
            tache.getStatutTache(),
            calcul.estimations().get(tache.getIdTache()),
            tache.getDateEcheance(),
            !calcul.parents().contains(tache.getIdTache()),
            modifiable
        );
    }

    private ResponseStatusException erreur(
            HttpStatus statut,
            String message) {

        return new ResponseStatusException(statut, message);
    }

    private record Calcul(
        Map<Integer, BigDecimal> estimations,
        Set<Integer> parents
    ) {
    }
}