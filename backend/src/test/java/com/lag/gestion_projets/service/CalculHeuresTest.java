package com.lag.gestion_projets.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.lag.gestion_projets.service.CalculHeures.Noeud;
import com.lag.gestion_projets.service.CalculHeures.Saisies;
import com.lag.gestion_projets.service.CalculHeures.Valeurs;

/**
 * Tests des règles de calcul du lot 1 (L1.5) : agrégation des heures réelles
 * sans double comptage et calcul de l'écart.
 */
class CalculHeuresTest {

    private static BigDecimal h(String valeur) {
        return new BigDecimal(valeur);
    }

    private static void egal(String attendu, BigDecimal obtenu) {
        assertEquals(0, h(attendu).compareTo(obtenu),
            "attendu " + attendu + " h, obtenu " + obtenu + " h");
    }

    /*
     * Scénario de référence (données du sprint 4) :
     *   6 Test (parent)
     *   ├── 7 sous tests (parent, estimation saisie 6 h ignorée)
     *   │   └── 8 sous sous test (finale, 7 h)
     *   └── 9 à valider (finale, 4 h)
     */
    private static final List<Noeud> PROJET = List.of(
        new Noeud(6, null, h("0")),
        new Noeud(7, 6, h("6")),
        new Noeud(8, 7, h("7")),
        new Noeud(9, 6, h("4"))
    );

    @Test
    void lesEstimationsDesParentsSontLaSommeDesTachesFinales() {
        Map<Integer, Valeurs> valeurs = CalculHeures.calculer(PROJET, Map.of());

        egal("7", valeurs.get(8).estimees());
        egal("7", valeurs.get(7).estimees());   // l'estimation propre (6 h) ne compte pas
        egal("4", valeurs.get(9).estimees());
        egal("11", valeurs.get(6).estimees());

        assertTrue(valeurs.get(8).finale());
        assertFalse(valeurs.get(7).finale());
    }

    @Test
    void lesHeuresReellesRemontentSansDoubleComptage() {
        Map<Integer, Saisies> saisies = Map.of(
            8, new Saisies(h("5.5"), h("2")),
            9, new Saisies(h("3"), h("3"))
        );

        Map<Integer, Valeurs> valeurs = CalculHeures.calculer(PROJET, saisies);

        egal("5.5", valeurs.get(7).reelles());
        egal("8.5", valeurs.get(6).reelles());   // 5,5 + 3, une seule fois
        egal("5", valeurs.get(6).approuvees());

        Valeurs projet = CalculHeures.totalRacines(PROJET, valeurs);
        egal("8.5", projet.reelles());
        egal("11", projet.estimees());
    }

    @Test
    void lEcartEstPositifEnCasDeDepassement() {
        Map<Integer, Valeurs> valeurs = CalculHeures.calculer(
            PROJET,
            Map.of(9, new Saisies(h("6.25"), h("0")))
        );

        egal("2.25", valeurs.get(9).ecart());    // 6,25 réelles − 4 estimées
        egal("-4.75", valeurs.get(6).ecart());   // 6,25 − 11
    }

    @Test
    void lesHeuresDUneTacheDevenueParenteSontConservees() {
        // La tâche 7 avait reçu 2 h avant d'avoir une sous-tâche.
        Map<Integer, Valeurs> valeurs = CalculHeures.calculer(
            PROJET,
            Map.of(
                7, new Saisies(h("2"), h("2")),
                8, new Saisies(h("1"), h("0"))
            )
        );

        egal("3", valeurs.get(7).reelles());
        egal("3", valeurs.get(6).reelles());
    }

    @Test
    void uneTacheSansSaisieAZeroHeureReelle() {
        Map<Integer, Valeurs> valeurs = CalculHeures.calculer(PROJET, Map.of());

        egal("0", valeurs.get(9).reelles());
        egal("-4", valeurs.get(9).ecart());
    }

    @Test
    void uneBoucleDansLaHierarchieEstRefusee() {
        List<Noeud> boucle = List.of(
            new Noeud(1, 2, h("1")),
            new Noeud(2, 1, h("1"))
        );

        assertThrows(IllegalStateException.class,
            () -> CalculHeures.calculer(boucle, Map.of()));
    }

    @Test
    void unParentAbsentEstRefuse() {
        List<Noeud> orphelin = List.of(new Noeud(1, 99, h("1")));

        assertThrows(IllegalStateException.class,
            () -> CalculHeures.calculer(orphelin, Map.of()));
    }
}
