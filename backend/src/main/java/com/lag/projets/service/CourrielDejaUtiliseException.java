package com.lag.projets.service;

/** Levée quand on tente de créer un compte avec un courriel déjà enregistré. */
public class CourrielDejaUtiliseException extends RuntimeException {

    public CourrielDejaUtiliseException(String courriel) {
        super("Le courriel " + courriel + " est déjà utilisé par un autre compte.");
    }
}
