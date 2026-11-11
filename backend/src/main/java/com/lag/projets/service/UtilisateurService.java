package com.lag.projets.service;

import com.lag.projets.model.Utilisateur;
import com.lag.projets.model.UtilisateurForm;
import com.lag.projets.repository.UtilisateurRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** Règles métier sur les utilisateurs. */
@Service
public class UtilisateurService {

    private final UtilisateurRepository repository;

    public UtilisateurService(UtilisateurRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Utilisateur> listerTous() {
        return repository.findAllByOrderByNomAscPrenomAsc();
    }

    /**
     * Crée un utilisateur. Les espaces superflus sont retirés et le courriel
     * est mis en minuscules pour que deux comptes ne partagent pas la même adresse.
     *
     * @throws CourrielDejaUtiliseException si le courriel existe déjà
     */
    @Transactional
    public Utilisateur creer(UtilisateurForm form) {
        String courriel = form.getCourriel().trim().toLowerCase(Locale.ROOT);
        if (repository.existsByCourrielIgnoreCase(courriel)) {
            throw new CourrielDejaUtiliseException(courriel);
        }
        Utilisateur utilisateur = new Utilisateur(form.getPrenom().trim(), form.getNom().trim(), courriel);
        try {
            return repository.saveAndFlush(utilisateur);
        } catch (DataIntegrityViolationException e) {
            // Deux créations simultanées avec le même courriel : la contrainte unique de MySQL tranche.
            throw new CourrielDejaUtiliseException(courriel);
        }
    }
}
