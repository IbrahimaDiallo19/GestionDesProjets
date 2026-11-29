package com.lag.gestion_projets.entity;

import java.io.Serializable;
import java.util.Objects;

public class AffectationTacheId implements Serializable {

    private static final long serialVersionUID = 1L;

    private Integer idTache;
    private Integer idEmploye;

    public AffectationTacheId() {
    }

    public AffectationTacheId(Integer idTache, Integer idEmploye) {
        this.idTache = idTache;
        this.idEmploye = idEmploye;
    }

    public Integer getIdTache() {
        return idTache;
    }

    public Integer getIdEmploye() {
        return idEmploye;
    }

    @Override
    public boolean equals(Object objet) {
        if (this == objet) return true;

        if (!(objet instanceof AffectationTacheId autre)) {
            return false;
        }

        return Objects.equals(idTache, autre.idTache)
            && Objects.equals(idEmploye, autre.idEmploye);
    }

    @Override
    public int hashCode() {
        return Objects.hash(idTache, idEmploye);
    }
}