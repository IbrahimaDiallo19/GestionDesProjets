package com.lag.gestion_projets.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

@Entity
@Table(name = "affectation_tache")
@IdClass(AffectationTacheId.class)
public class AffectationTache {

    @Id
    @Column(name = "id_tache", nullable = false)
    private Integer idTache;

    @Id
    @Column(name = "id_employe", nullable = false)
    private Integer idEmploye;

    public AffectationTache() {
    }

    public AffectationTache(Integer idTache, Integer idEmploye) {
        this.idTache = idTache;
        this.idEmploye = idEmploye;
    }

    public Integer getIdTache() {
        return idTache;
    }

    public Integer getIdEmploye() {
        return idEmploye;
    }
}