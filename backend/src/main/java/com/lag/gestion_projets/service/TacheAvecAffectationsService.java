package com.lag.gestion_projets.service;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lag.gestion_projets.dto.AffectationTacheDto;
import com.lag.gestion_projets.dto.TacheDto;

@Service
public class TacheAvecAffectationsService {

    private final TacheService tacheService;
    private final AffectationTacheService affectationService;

    public TacheAvecAffectationsService(
            TacheService tacheService,
            AffectationTacheService affectationService) {
        this.tacheService = tacheService;
        this.affectationService = affectationService;
    }

    @Transactional
    public TacheDto.Reponse creer(
            Integer idProjet,
            TacheDto.Creation tache,
            List<Integer> idEmployes,
            Authentication authentication) {

        TacheDto.Reponse resultat = tacheService.creer(
            idProjet, tache, authentication
        );

        affectationService.enregistrer(
            idProjet,
            resultat.idTache(),
            new AffectationTacheDto.Enregistrement(idEmployes),
            authentication
        );

        return resultat;
    }

    @Transactional
    public TacheDto.Reponse modifier(
            Integer idProjet,
            Integer idTache,
            TacheDto.Modification tache,
            List<Integer> idEmployes,
            Authentication authentication) {

        TacheDto.Reponse resultat = tacheService.modifier(
            idProjet, idTache, tache, authentication
        );

        affectationService.enregistrer(
            idProjet,
            idTache,
            new AffectationTacheDto.Enregistrement(idEmployes),
            authentication
        );

        return resultat;
    }
}
