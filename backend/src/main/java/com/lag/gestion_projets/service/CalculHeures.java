package com.lag.gestion_projets.service;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Calcul des heures estimées, réelles et approuvées d'une hiérarchie de
 * tâches (L1.5, règles de calcul du cahier des charges).
 *
 * <ul>
 *   <li>Une tâche finale garde sa propre estimation ; une tâche parente
 *       prend la somme de ses tâches finales (comme TacheService).</li>
 *   <li>Les heures réelles d'une tâche sont ses propres saisies plus celles
 *       de toute sa branche : chaque saisie est comptée une seule fois.</li>
 *   <li>Écart = heures réelles − heures estimées (positif = dépassement).</li>
 * </ul>
 *
 * Classe sans dépendance à Spring : elle se teste directement.
 */
public final class CalculHeures {

    /** Une tâche de la hiérarchie : identifiant, parent et estimation saisie. */
    public record Noeud(
        Integer idTache,
        Integer idTacheParente,
        BigDecimal heuresEstimees
    ) {
    }

    /** Heures saisies directement sur une tâche. */
    public record Saisies(
        BigDecimal reelles,
        BigDecimal approuvees
    ) {
        public static final Saisies AUCUNE =
            new Saisies(BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /** Résultat pour une tâche, cumul de sa branche compris. */
    public record Valeurs(
        BigDecimal estimees,
        BigDecimal reelles,
        BigDecimal approuvees,
        boolean finale
    ) {
        public BigDecimal ecart() {
            return reelles.subtract(estimees);
        }
    }

    private CalculHeures() {
    }

    /**
     * Calcule les valeurs de chaque tâche.
     *
     * @param noeuds  toutes les tâches des projets concernés
     * @param saisies heures saisies directement sur chaque tâche (absentes = 0)
     * @throws IllegalStateException si un parent est absent ou si la hiérarchie boucle
     */
    public static Map<Integer, Valeurs> calculer(
            Collection<Noeud> noeuds,
            Map<Integer, Saisies> saisies) {

        Map<Integer, Noeud> index = new HashMap<>();
        Map<Integer, Integer> enfantsRestants = new HashMap<>();
        Set<Integer> parents = new HashSet<>();

        for (Noeud noeud : noeuds) {
            index.put(noeud.idTache(), noeud);
            enfantsRestants.put(noeud.idTache(), 0);
        }

        for (Noeud noeud : noeuds) {
            Integer parent = noeud.idTacheParente();

            if (parent == null) continue;

            if (!index.containsKey(parent)) {
                throw new IllegalStateException(
                    "La tâche parente " + parent + " est absente de la hiérarchie."
                );
            }

            parents.add(parent);
            enfantsRestants.merge(parent, 1, Integer::sum);
        }

        Map<Integer, BigDecimal> estimees = new HashMap<>();
        Map<Integer, BigDecimal> reelles = new HashMap<>();
        Map<Integer, BigDecimal> approuvees = new HashMap<>();
        ArrayDeque<Integer> file = new ArrayDeque<>();

        for (Noeud noeud : noeuds) {
            Integer id = noeud.idTache();
            boolean finale = !parents.contains(id);

            estimees.put(id,
                finale && noeud.heuresEstimees() != null
                    ? noeud.heuresEstimees()
                    : BigDecimal.ZERO
            );

            // Les saisies propres d'une tâche comptent une fois, même si
            // elle est devenue parente après avoir reçu des heures.
            Saisies propres = saisies.getOrDefault(id, Saisies.AUCUNE);
            reelles.put(id, valeur(propres.reelles()));
            approuvees.put(id, valeur(propres.approuvees()));

            if (finale) file.addLast(id);
        }

        // Remontée des feuilles vers les racines : un parent n'est traité
        // qu'une fois tous ses enfants additionnés.
        int traites = 0;

        while (!file.isEmpty()) {
            Integer id = file.removeFirst();
            traites++;

            Integer parent = index.get(id).idTacheParente();

            if (parent == null) continue;

            estimees.merge(parent, estimees.get(id), BigDecimal::add);
            reelles.merge(parent, reelles.get(id), BigDecimal::add);
            approuvees.merge(parent, approuvees.get(id), BigDecimal::add);

            if (enfantsRestants.merge(parent, -1, Integer::sum) == 0) {
                file.addLast(parent);
            }
        }

        if (traites != index.size()) {
            throw new IllegalStateException(
                "Une boucle existe dans la hiérarchie des tâches."
            );
        }

        Map<Integer, Valeurs> resultat = new HashMap<>();

        for (Integer id : index.keySet()) {
            resultat.put(id, new Valeurs(
                estimees.get(id),
                reelles.get(id),
                approuvees.get(id),
                !parents.contains(id)
            ));
        }

        return resultat;
    }

    /** Somme des tâches racines : le total d'un projet, sans double comptage. */
    public static Valeurs totalRacines(
            Collection<Noeud> noeuds,
            Map<Integer, Valeurs> valeurs) {

        BigDecimal estimees = BigDecimal.ZERO;
        BigDecimal reelles = BigDecimal.ZERO;
        BigDecimal approuvees = BigDecimal.ZERO;

        for (Noeud noeud : noeuds) {
            if (noeud.idTacheParente() != null) continue;

            Valeurs racine = valeurs.get(noeud.idTache());
            estimees = estimees.add(racine.estimees());
            reelles = reelles.add(racine.reelles());
            approuvees = approuvees.add(racine.approuvees());
        }

        return new Valeurs(estimees, reelles, approuvees, false);
    }

    private static BigDecimal valeur(BigDecimal nombre) {
        return nombre == null ? BigDecimal.ZERO : nombre;
    }
}
