package com.lag.projets.controller;

import com.lag.projets.model.UtilisateurForm;
import com.lag.projets.service.CourrielDejaUtiliseException;
import com.lag.projets.service.UtilisateurService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Page « Gestion des utilisateurs » de l'espace administrateur. */
@Controller
@RequestMapping("/admin")
public class UtilisateurController {

    private static final String VUE = "admin/utilisateurs";

    private final UtilisateurService service;

    public UtilisateurController(UtilisateurService service) {
        this.service = service;
    }

    /** Les deux adresses mènent à la même page, pour que les liens des maquettes restent valides. */
    @GetMapping({"/utilisateurs", "/utilisateurs.html"})
    public String afficher(Model model) {
        if (!model.containsAttribute("utilisateurForm")) {
            model.addAttribute("utilisateurForm", new UtilisateurForm());
        }
        model.addAttribute("utilisateurs", service.listerTous());
        return VUE;
    }

    @PostMapping("/utilisateurs")
    public String creer(@Valid @ModelAttribute("utilisateurForm") UtilisateurForm form,
                        BindingResult erreurs,
                        Model model,
                        RedirectAttributes redirection) {
        if (!erreurs.hasErrors()) {
            try {
                service.creer(form);
                redirection.addFlashAttribute("message", "Utilisateur " + form.getPrenom().trim() + " " + form.getNom().trim() + " créé.");
                return "redirect:/admin/utilisateurs";
            } catch (CourrielDejaUtiliseException e) {
                erreurs.rejectValue("courriel", "courriel.duplique", e.getMessage());
            }
        }
        // Formulaire invalide : on réaffiche la page avec la fenêtre ouverte et les messages d'erreur.
        model.addAttribute("utilisateurs", service.listerTous());
        model.addAttribute("ouvrirFormulaire", true);
        return VUE;
    }
}
