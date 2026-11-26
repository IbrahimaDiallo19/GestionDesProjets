package com.lag.gestion_projets.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.*;

/**
 * Heures travaillées par un employé sur une tâche finale, à une date (US-13).
 * Une saisie appartient toujours à la feuille de la semaine et du projet
 * de sa tâche ; elle suit le statut de cette feuille.
 */
@Entity
@Table(name = "saisie_temps")
public class SaisieTemps {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_saisie")
    private Integer idSaisie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_feuille", nullable = false)
    private FeuilleTemps feuille;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tache", nullable = false)
    private Tache tache;

    @Column(name = "date_travail", nullable = false)
    private LocalDate dateTravail;

    @Column(
        name = "heures",
        nullable = false,
        precision = 4,
        scale = 2
    )
    private BigDecimal heures;

    @Column(name = "note", nullable = false, length = 255)
    private String note;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private LocalDateTime dateCreation;

    @Column(name = "date_modification")
    private LocalDateTime dateModification;

    public SaisieTemps() {
    }

    @PrePersist
    void avantCreation() {
        dateCreation = LocalDateTime.now();
    }

    @PreUpdate
    void avantModification() {
        dateModification = LocalDateTime.now();
    }

    public Integer getIdSaisie() {
        return idSaisie;
    }

    public FeuilleTemps getFeuille() {
        return feuille;
    }

    public void setFeuille(FeuilleTemps feuille) {
        this.feuille = feuille;
    }

    public Tache getTache() {
        return tache;
    }

    public void setTache(Tache tache) {
        this.tache = tache;
    }

    public LocalDate getDateTravail() {
        return dateTravail;
    }

    public void setDateTravail(LocalDate dateTravail) {
        this.dateTravail = dateTravail;
    }

    public BigDecimal getHeures() {
        return heures;
    }

    public void setHeures(BigDecimal heures) {
        this.heures = heures;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public LocalDateTime getDateModification() {
        return dateModification;
    }
}
