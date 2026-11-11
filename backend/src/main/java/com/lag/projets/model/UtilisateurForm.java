package com.lag.projets.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Données saisies dans le formulaire « Nouvel utilisateur ».
 * On ne lie pas le formulaire directement à l'entité pour que l'utilisateur
 * ne puisse pas choisir lui-même l'id ou la date de création.
 */
public class UtilisateurForm {

    @NotBlank(message = "Le prénom est obligatoire.")
    @Size(max = 50, message = "Le prénom ne doit pas dépasser 50 caractères.")
    private String prenom;

    @NotBlank(message = "Le nom est obligatoire.")
    @Size(max = 50, message = "Le nom ne doit pas dépasser 50 caractères.")
    private String nom;

    @NotBlank(message = "Le courriel est obligatoire.")
    @Email(message = "Le courriel n'est pas valide.")
    @Size(max = 100, message = "Le courriel ne doit pas dépasser 100 caractères.")
    private String courriel;

    public UtilisateurForm() {
    }

    public UtilisateurForm(String prenom, String nom, String courriel) {
        this.prenom = prenom;
        this.nom = nom;
        this.courriel = courriel;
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
}
