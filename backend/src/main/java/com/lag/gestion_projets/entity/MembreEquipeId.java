package com.lag.gestion_projets.entity;

import java.io.Serializable;
import java.util.Objects;

public class MembreEquipeId implements Serializable {

  private static final long serialVersionUID = 1L;
  private Integer idEquipe;
  private Integer idEmploye;

  public MembreEquipeId() {}

  public MembreEquipeId(Integer idEquipe, Integer idEmploye) {
    this.idEquipe = idEquipe;
    this.idEmploye = idEmploye;
  }

  public Integer getIdEquipe() {
    return idEquipe;
  }

  public Integer getIdEmploye() {
    return idEmploye;
  }

  @Override
  public boolean equals(Object o) {
    return (
      this == o ||
      (o instanceof MembreEquipeId autre &&
        Objects.equals(idEquipe, autre.idEquipe) &&
        Objects.equals(idEmploye, autre.idEmploye))
    );
  }

  @Override
  public int hashCode() {
    return Objects.hash(idEquipe, idEmploye);
  }
}
