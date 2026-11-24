package com.lag.gestion_projets.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.*;

@Entity
@Table(name = "tache")
public class Tache {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tache")
    private Integer idTache;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_projet", nullable = false)
    private Projet projet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_tache_parente")
    private Tache tacheParente;

    @Column(name = "nom_tache", nullable = false, length = 100)
    private String nomTache;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(
        name = "statut_tache",
        nullable = false,
        length = 20
    )
    private String statutTache = "ACTIVE";

    @Column(
        name = "heures_estimees",
        nullable = false,
        precision = 6,
        scale = 2
    )
    private BigDecimal heuresEstimees = BigDecimal.ZERO;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;

    public Tache() {
    }

    public Integer getIdTache() {
        return idTache;
    }

    public Projet getProjet() {
        return projet;
    }

    public void setProjet(Projet projet) {
        this.projet = projet;
    }

    public Tache getTacheParente() {
        return tacheParente;
    }

    public void setTacheParente(Tache tacheParente) {
        this.tacheParente = tacheParente;
    }

    public String getNomTache() {
        return nomTache;
    }

    public void setNomTache(String nomTache) {
        this.nomTache = nomTache;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatutTache() {
        return statutTache;
    }

    public void setStatutTache(String statutTache) {
        this.statutTache = statutTache;
    }

    public BigDecimal getHeuresEstimees() {
        return heuresEstimees;
    }

    public void setHeuresEstimees(BigDecimal heuresEstimees) {
        this.heuresEstimees = heuresEstimees;
    }

    public LocalDate getDateEcheance() {
        return dateEcheance;
    }

    public void setDateEcheance(LocalDate dateEcheance) {
        this.dateEcheance = dateEcheance;
    }
}