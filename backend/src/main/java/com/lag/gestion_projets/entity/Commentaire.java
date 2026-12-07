package com.lag.gestion_projets.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
  name = "commentaire",
  uniqueConstraints = @UniqueConstraint(
    name = "uk_commentaire_tache",
    columnNames = { "id_commentaire", "id_tache" }
  )
)
public class Commentaire {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id_commentaire")
  private Integer idCommentaire;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "id_tache", nullable = false)
  private Tache tache;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "id_auteur", nullable = false)
  private Utilisateur auteur;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "id_parent")
  private Commentaire parent;

  @Column(name = "contenu", nullable = false, length = 4000)
  private String contenu;

  @Column(name = "date_publication", nullable = false)
  private LocalDateTime datePublication;

  @Column(name = "date_modification")
  private LocalDateTime dateModification;

  @Column(name = "a_recu_reponse", nullable = false)
  private boolean aRecuReponse;

  public Commentaire() {}

  public Integer getIdCommentaire() {
    return idCommentaire;
  }

  public Tache getTache() {
    return tache;
  }

  public void setTache(Tache v) {
    tache = v;
  }

  public Utilisateur getAuteur() {
    return auteur;
  }

  public void setAuteur(Utilisateur v) {
    auteur = v;
  }

  public Commentaire getParent() {
    return parent;
  }

  public void setParent(Commentaire v) {
    parent = v;
  }

  public String getContenu() {
    return contenu;
  }

  public void setContenu(String v) {
    contenu = v;
  }

  public LocalDateTime getDatePublication() {
    return datePublication;
  }

  public void setDatePublication(LocalDateTime v) {
    datePublication = v;
  }

  public LocalDateTime getDateModification() {
    return dateModification;
  }

  public void setDateModification(LocalDateTime v) {
    dateModification = v;
  }

  public boolean isARecuReponse() {
    return aRecuReponse;
  }

  public void setARecuReponse(boolean v) {
    aRecuReponse = v;
  }
}
