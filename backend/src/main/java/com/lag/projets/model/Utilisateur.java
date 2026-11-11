package com.lag.projets.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDate;

/**
 * Un utilisateur de l'application (table "utilisateur").
 * Pour ce sprint, seuls le prénom, le nom et le courriel sont gérés.
 */
@Entity
@Table(name = "utilisateur")
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String prenom;

    @Column(nullable = false, length = 50)
    private String nom;

    @Column(nullable = false, unique = true, length = 100)
    private String courriel;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private LocalDate dateCreation;

    protected Utilisateur() {
        // Constructeur vide exigé par JPA
    }

    public Utilisateur(String prenom, String nom, String courriel) {
        this.prenom = prenom;
        this.nom = nom;
        this.courriel = courriel;
    }

    @PrePersist
    void avantEnregistrement() {
        if (dateCreation == null) {
            dateCreation = LocalDate.now();
        }
    }

    /** Initiales affichées dans la pastille (ex. « Sophie Tremblay » donne « ST »). */
    public String getInitiales() {
        return (premiereLettre(prenom) + premiereLettre(nom)).toUpperCase();
    }

    public String getNomComplet() {
        return prenom + " " + nom;
    }

    private static String premiereLettre(String texte) {
        return texte == null || texte.isBlank() ? "" : texte.substring(0, 1);
    }

    public Long getId() {
        return id;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getCourriel() {
        return courriel;
    }

    public void setCourriel(String courriel) {
        this.courriel = courriel;
    }

    public LocalDate getDateCreation() {
        return dateCreation;
    }
}
