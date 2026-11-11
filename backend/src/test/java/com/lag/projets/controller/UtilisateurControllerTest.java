package com.lag.projets.controller;

import com.lag.projets.model.UtilisateurForm;
import com.lag.projets.repository.UtilisateurRepository;
import com.lag.projets.service.UtilisateurService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class UtilisateurControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UtilisateurService service;

    @Autowired
    private UtilisateurRepository repository;

    @BeforeEach
    void viderLaTable() {
        repository.deleteAll();
    }

    @Test
    void laPageAfficheLesUtilisateursDeLaBase() throws Exception {
        service.creer(new UtilisateurForm("Sophie", "Tremblay", "sophie.tremblay@lag.ca"));

        mvc.perform(get("/admin/utilisateurs"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/utilisateurs"))
                .andExpect(content().string(containsString("Sophie Tremblay")))
                .andExpect(content().string(containsString("sophie.tremblay@lag.ca")))
                .andExpect(content().string(not(containsString("Marc-André Bouchard"))));
    }

    @Test
    void lAncienneAdresseDeLaMaquetteMeneALaMemePage() throws Exception {
        mvc.perform(get("/admin/utilisateurs.html"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/utilisateurs"));
    }

    @Test
    void unFormulaireValideCreeLUtilisateurEtRedirige() throws Exception {
        mvc.perform(post("/admin/utilisateurs")
                        .param("prenom", "Djan")
                        .param("nom", "Doumbia")
                        .param("courriel", "djan.doumbia@lag.ca"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/utilisateurs"))
                .andExpect(flash().attribute("message", "Utilisateur Djan Doumbia créé."));

        assertThat(repository.existsByCourrielIgnoreCase("djan.doumbia@lag.ca")).isTrue();
    }

    @Test
    void unFormulaireIncompletEstRefuseAvecUnMessage() throws Exception {
        mvc.perform(post("/admin/utilisateurs")
                        .param("prenom", "")
                        .param("nom", "Doumbia")
                        .param("courriel", "pas-un-courriel"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("utilisateurForm", "prenom", "courriel"))
                .andExpect(content().string(containsString("Le prénom est obligatoire.")))
                .andExpect(content().string(containsString("data-ouvrir=\"true\"")));

        assertThat(repository.count()).isZero();
    }

    @Test
    void unCourrielEnDoubleEstRefuseAvecUnMessage() throws Exception {
        service.creer(new UtilisateurForm("Sophie", "Tremblay", "sophie.tremblay@lag.ca"));

        mvc.perform(post("/admin/utilisateurs")
                        .param("prenom", "Autre")
                        .param("nom", "Personne")
                        .param("courriel", "sophie.tremblay@lag.ca"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("utilisateurForm", "courriel"))
                .andExpect(content().string(containsString("est déjà utilisé")));

        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void lesFichiersDuFrontendSontServis() throws Exception {
        mvc.perform(get("/css/style.css")).andExpect(status().isOk());
        mvc.perform(get("/admin/tableau-de-bord.html")).andExpect(status().isOk());
    }
}
