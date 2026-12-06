package com.lag.gestion_projets.entity;

import jakarta.persistence.*;

@Entity
@Table(
  name = "equipe",
  uniqueConstraints = @UniqueConstraint(
    name = "uk_equipe_projet",
    columnNames = { "id_equipe", "id_projet" }
  )
)
public class Equipe {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(name = "id_equipe")
  private Integer idEquipe;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "id_projet", nullable = false)
  private Projet projet;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "id_equipe_parente")
  private Equipe equipeParente;

  @Column(name = "nom", nullable = false, length = 100)
  private String nom;

  public Equipe() {}

  public Integer getIdEquipe() {
    return idEquipe;
  }

  public Projet getProjet() {
    return projet;
  }

  public void setProjet(Projet projet) {
    this.projet = projet;
  }

  public Equipe getEquipeParente() {
    return equipeParente;
  }

  public void setEquipeParente(Equipe equipeParente) {
    this.equipeParente = equipeParente;
  }

  public String getNom() {
    return nom;
  }

  public void setNom(String nom) {
    this.nom = nom;
  }
}
