package com.lag.gestion_projets.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "utilisateur")
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_utilisateur")
    private Integer idUtilisateur;

    @Column(name = "nom", nullable = false, length = 50)
    private String nom;

    @Column(name = "prenom", nullable = false, length = 50)
    private String prenom;

    @Column(name = "courriel", nullable = false, unique = true, length = 100)
    private String courriel;

    @Column(name = "mot_de_passe_hash", nullable = false, length = 255)
    private String motDePasseHash;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_role", nullable = false)
    private Role role;

    @Column(name = "est_actif")
    private Boolean estActif = true;

    @Column(name = "changement_mot_de_passe_requis", nullable = false)
    private boolean changementMotDePasseRequis = false;
    @Column(name = "acces_provisoire_consomme", nullable = false)
    private boolean accesProvisoireConsomme = false;
    @Column(name = "acces_provisoire_expire_le")
    private java.time.LocalDateTime accesProvisoireExpireLe;
    @Column(name = "version_acces", nullable = false)
    private long versionAcces = 0;
    @Column(name = "statut_courriel", nullable = false, length = 30)
    private String statutCourriel = "NON_APPLICABLE";

    public boolean isChangementMotDePasseRequis() { return changementMotDePasseRequis; }
    public void setChangementMotDePasseRequis(boolean v) { changementMotDePasseRequis = v; }
    public boolean isAccesProvisoireConsomme() { return accesProvisoireConsomme; }
    public void setAccesProvisoireConsomme(boolean v) { accesProvisoireConsomme = v; }
    public java.time.LocalDateTime getAccesProvisoireExpireLe() { return accesProvisoireExpireLe; }
    public void setAccesProvisoireExpireLe(java.time.LocalDateTime v) { accesProvisoireExpireLe = v; }
    public long getVersionAcces() { return versionAcces; }
    public void setVersionAcces(long v) { versionAcces = v; }
    public String getStatutCourriel() { return statutCourriel; }
    public void setStatutCourriel(String v) { statutCourriel = v; }

    public Utilisateur() {
    }

    public Integer getIdUtilisateur() {
        return idUtilisateur;
    }

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getCourriel() {
        return courriel;
    }

    public void setCourriel(String courriel) {
        this.courriel = courriel;
    }

    public String getMotDePasseHash() {
        return motDePasseHash;
    }

    public void setMotDePasseHash(String motDePasseHash) {
        this.motDePasseHash = motDePasseHash;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public Boolean getEstActif() {
        return estActif;
    }

    public void setEstActif(Boolean estActif) {
        this.estActif = estActif;
    }
}