package com.lag.gestion_projets.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "membre_equipe")
@IdClass(MembreEquipeId.class)
public class MembreEquipe {

  @Id
  @Column(name = "id_equipe", nullable = false)
  private Integer idEquipe;

  @Id
  @Column(name = "id_employe", nullable = false)
  private Integer idEmploye;

  public MembreEquipe() {}

  public MembreEquipe(Integer idEquipe, Integer idEmploye) {
    this.idEquipe = idEquipe;
    this.idEmploye = idEmploye;
  }

  public Integer getIdEquipe() {
    return idEquipe;
  }

  public Integer getIdEmploye() {
    return idEmploye;
  }
}
