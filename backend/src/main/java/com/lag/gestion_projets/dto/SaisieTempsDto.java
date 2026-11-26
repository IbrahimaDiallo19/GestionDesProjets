package com.lag.gestion_projets.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class SaisieTempsDto {

    private SaisieTempsDto() {
    }

    /** Données envoyées par le formulaire de saisie (création ou modification). */
    public record Enregistrement(
        Integer idTache,
        LocalDate dateTravail,
        BigDecimal heures,
        String note
    ) {
    }

    /** Une saisie affichée dans « Saisies récentes ». */
    public record Reponse(
        Integer idSaisie,
        Integer idTache,
        String nomTache,
        Integer idProjet,
        String codeProjet,
        String titreProjet,
        LocalDate dateTravail,
        BigDecimal heures,
        String note,
        Integer idFeuille,
        String statutFeuille,
        boolean modifiable
    ) {
    }

    /** Une tâche qui accepte des heures : finale, affectée et non terminée. */
    public record TacheSaisissable(
        Integer idTache,
        String nomTache,
        Integer idProjet,
        String codeProjet,
        String titreProjet,
        LocalDate dateEcheance,
        boolean enRetard
    ) {
    }

    /** Heures de l'employé connecté sur une tâche affectée (branche comprise). */
    public record MesHeures(
        Integer idTache,
        BigDecimal reelles,
        BigDecimal approuvees
    ) {
    }
}
