package com.lag.projets.service;

import com.lag.projets.model.Utilisateur;
import com.lag.projets.model.UtilisateurForm;
import com.lag.projets.repository.UtilisateurRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class UtilisateurServiceTest {

    @Autowired
    private UtilisateurService service;

    @Autowired
    private UtilisateurRepository repository;

    @BeforeEach
    void viderLaTable() {
        repository.deleteAll();
    }

    @Test
    void creerEnregistreLUtilisateurAvecDesDonneesNettoyees() {
        Utilisateur cree = service.creer(new UtilisateurForm("  Djan ", " Doumbia ", " Djan.Doumbia@LAG.ca "));

        assertThat(cree.getId()).isNotNull();
        assertThat(cree.getPrenom()).isEqualTo("Djan");
        assertThat(cree.getNom()).isEqualTo("Doumbia");
        assertThat(cree.getCourriel()).isEqualTo("djan.doumbia@lag.ca");
        assertThat(cree.getDateCreation()).isEqualTo(LocalDate.now());
        assertThat(cree.getInitiales()).isEqualTo("DD");
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void creerRefuseUnCourrielDejaUtiliseMemeAvecDesMajuscules() {
        service.creer(new UtilisateurForm("Sophie", "Tremblay", "sophie.tremblay@lag.ca"));

        assertThatThrownBy(() -> service.creer(new UtilisateurForm("Autre", "Personne", "Sophie.Tremblay@lag.ca")))
                .isInstanceOf(CourrielDejaUtiliseException.class);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void listerTousTrieParNomPuisPrenom() {
        service.creer(new UtilisateurForm("Émilie", "Roy", "emilie.roy@lag.ca"));
        service.creer(new UtilisateurForm("Marc", "Bouchard", "marc.bouchard@lag.ca"));
        service.creer(new UtilisateurForm("Anne", "Bouchard", "anne.bouchard@lag.ca"));

        List<String> noms = service.listerTous().stream().map(Utilisateur::getNomComplet).toList();

        assertThat(noms).containsExactly("Anne Bouchard", "Marc Bouchard", "Émilie Roy");
    }
}
