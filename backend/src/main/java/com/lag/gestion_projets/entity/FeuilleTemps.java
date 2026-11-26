package com.lag.gestion_projets.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;

/**
 * Feuille de temps hebdomadaire d'un employé pour un projet (US-15).
 * Une seule feuille par employé, projet et semaine (lundi).
 * Une feuille APPROUVEE est verrouillée définitivement (US-16, ENF-04).
 */
@Entity
@Table(name = "feuille_temps")
public class FeuilleTemps {

    public static final String BROUILLON = "BROUILLON";
    public static final String SOUMISE = "SOUMISE";
    public static final String REJETEE = "REJETEE";
    public static final String APPROUVEE = "APPROUVEE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_feuille")
    private Integer idFeuille;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_employe", nullable = false)
    private Utilisateur employe;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_projet", nullable = false)
    private Projet projet;

    // Lundi de la semaine : la date contient aussi l'année.
    @Column(name = "semaine_debut", nullable = false)
    private LocalDate semaineDebut;

    @Column(name = "statut_feuille", nullable = false, length = 20)
    private String statutFeuille = BROUILLON;

    @Column(name = "date_soumission")
    private LocalDateTime dateSoumission;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_approbateur")
    private Utilisateur approbateur;

    @Column(name = "date_decision")
    private LocalDateTime dateDecision;

    @Column(name = "motif_rejet", length = 500)
    private String motifRejet;

    public FeuilleTemps() {
    }

    public FeuilleTemps(
            Utilisateur employe,
            Projet projet,
            LocalDate semaineDebut) {

        this.employe = employe;
        this.projet = projet;
        this.semaineDebut = semaineDebut;
    }

    /** Les saisies ne peuvent changer qu'en brouillon ou après un rejet (US-14). */
    public boolean estModifiable() {
        return BROUILLON.equals(statutFeuille)
            || REJETEE.equals(statutFeuille);
    }

    /** Une feuille approuvée ne change plus, quel que soit le rôle (ENF-04). */
    public boolean estVerrouillee() {
        return APPROUVEE.equals(statutFeuille);
    }

    /** Dimanche de la semaine couverte par la feuille. */
    public LocalDate getSemaineFin() {
        return semaineDebut == null ? null : semaineDebut.plusDays(6);
    }

    public Integer getIdFeuille() {
        return idFeuille;
    }

    public Utilisateur getEmploye() {
        return employe;
    }

    public void setEmploye(Utilisateur employe) {
        this.employe = employe;
    }

    public Projet getProjet() {
        return projet;
    }

    public void setProjet(Projet projet) {
        this.projet = projet;
    }

    public LocalDate getSemaineDebut() {
        return semaineDebut;
    }

    public void setSemaineDebut(LocalDate semaineDebut) {
        this.semaineDebut = semaineDebut;
    }

    public String getStatutFeuille() {
        return statutFeuille;
    }

    public void setStatutFeuille(String statutFeuille) {
        this.statutFeuille = statutFeuille;
    }

    public LocalDateTime getDateSoumission() {
        return dateSoumission;
    }

    public void setDateSoumission(LocalDateTime dateSoumission) {
        this.dateSoumission = dateSoumission;
    }

    public Utilisateur getApprobateur() {
        return approbateur;
    }

    public void setApprobateur(Utilisateur approbateur) {
        this.approbateur = approbateur;
    }

    public LocalDateTime getDateDecision() {
        return dateDecision;
    }

    public void setDateDecision(LocalDateTime dateDecision) {
        this.dateDecision = dateDecision;
    }

    public String getMotifRejet() {
        return motifRejet;
    }

    public void setMotifRejet(String motifRejet) {
        this.motifRejet = motifRejet;
    }
}
