package com.lag.gestion_projets.entity;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.*;

@Entity
@Table(name = "projet")
public class Projet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_projet")
    private Integer idProjet;

    @Column(
        name = "code_projet",
        nullable = false,
        unique = true,
        updatable = false,
        length = 20
    )
    private String codeProjet;

    @Column(name = "titre", nullable = false, length = 100)
    private String titre;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_gestionnaire", nullable = false)
    private Utilisateur gestionnaire;

    @Column(name = "est_template")
    private Boolean estTemplate = false;

    @Column(
        name = "heures_estimees_totales",
        precision = 8,
        scale = 2
    )
    private BigDecimal heuresEstimeesTotales = BigDecimal.ZERO;

    @Column(name = "date_debut")
    private LocalDate dateDebut;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;

    @Column(name = "statut_projet", nullable = false, length = 20)
    private String statutProjet = "ACTIF";

    public Projet() {
    }

    public Integer getIdProjet() {
        return idProjet;
    }

    public String getCodeProjet() {
        return codeProjet;
    }

    public void setCodeProjet(String codeProjet) {
        this.codeProjet = codeProjet;
    }

    public String getTitre() {
        return titre;
    }

    public void setTitre(String titre) {
        this.titre = titre;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Utilisateur getGestionnaire() {
        return gestionnaire;
    }

    public void setGestionnaire(Utilisateur gestionnaire) {
        this.gestionnaire = gestionnaire;
    }

    public Boolean getEstTemplate() {
        return estTemplate;
    }

    public void setEstTemplate(Boolean estTemplate) {
        this.estTemplate = estTemplate;
    }

    public BigDecimal getHeuresEstimeesTotales() {
        return heuresEstimeesTotales;
    }

    public void setHeuresEstimeesTotales(
            BigDecimal heuresEstimeesTotales) {
        this.heuresEstimeesTotales = heuresEstimeesTotales;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public void setDateDebut(LocalDate dateDebut) {
        this.dateDebut = dateDebut;
    }

    public LocalDate getDateEcheance() {
        return dateEcheance;
    }

    public void setDateEcheance(LocalDate dateEcheance) {
        this.dateEcheance = dateEcheance;
    }

    public String getStatutProjet() {
        return statutProjet;
    }

    public void setStatutProjet(String statutProjet) {
        this.statutProjet = statutProjet;
    }
}