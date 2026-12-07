(() => {
  "use strict";

  const formulaire = document.getElementById("projectForm");

  if (!formulaire) return;

  const tbody = document.getElementById("projectsBody");
  const recherche = document.getElementById("projectSearch");
  const portee = document.getElementById("projectScope");
  const filtreStatut = document.getElementById("projectStatusFilter");
  const compteur = document.getElementById("projectCount");
  const resume = document.getElementById("projectSummary");

  const erreurListe = document.getElementById("projectListError");
  const succes = document.getElementById("projectSuccess");
  const erreurFormulaire = document.getElementById("projectFormError");

  const boutonNouveau = document.getElementById("newProject");
  const boutonActualiser = document.getElementById("refreshProjects");
  const boutonEnregistrer = document.getElementById("saveProject");

  const titreFenetre = document.getElementById("projectModalTitle");
  const notice = document.getElementById("projectFormNotice");

  const champs = {
    code: document.getElementById("pCode"),
    nom: document.getElementById("pName"),
    budget: document.getElementById("pBudget"),
    statut: document.getElementById("pStatus"),
    debut: document.getElementById("pStart"),
    echeance: document.getElementById("pEnd"),
    description: document.getElementById("pDesc")
  };

  const statuts = {
    ACTIF: {
      libelle: "Actif",
      classe: "badge-actif"
    },
    EN_ATTENTE: {
      libelle: "En attente",
      classe: "text-bg-warning"
    },
    COMPLETE: {
      libelle: "Complété",
      classe: "badge-employe"
    }
  };

  let projets = [];
  let idModification = null;
  let consultation = false;
  let enregistrementEnCours = false;
  let numeroChargement = 0;

  function afficherErreur(element, message) {
    element.textContent = message;
    element.classList.remove("d-none");
  }

  function messageErreur(erreur) {
    if (erreur.name === "AbortError") {
      return "Le serveur met trop de temps à répondre. Réessaie.";
    }

    if (erreur instanceof TypeError) {
      return "Impossible de joindre le serveur. Vérifie que Spring Boot fonctionne.";
    }

    return erreur.message || "Une erreur est survenue.";
  }

  function normaliser(valeur) {
    return String(valeur ?? "")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLowerCase()
      .trim();
  }

  async function demanderJson(url, options = {}) {
    const controleur = new AbortController();

    const delai = setTimeout(() => {
      controleur.abort();
    }, 15000);

    try {
      const reponse = await fetch(url, {
        ...options,
        credentials: "same-origin",
        cache: "no-store",
        signal: controleur.signal,
        headers: {
          Accept: "application/json",
          ...options.headers
        }
      });

      if (reponse.redirected || reponse.status === 401) {
        throw new Error(
          "Session expirée. Reconnecte-toi à ton espace gestionnaire."
        );
      }

      const type = reponse.headers.get("content-type") ?? "";

      const resultat = type.includes("application/json")
        ? await reponse.json().catch(() => null)
        : null;

      if (!reponse.ok) {
        const messages = {
          400: "Les données envoyées sont invalides.",
          401: "Une connexion est nécessaire.",
          403: "Accès refusé ou session expirée.",
          404: "L'adresse de l'API est introuvable.",
          405: "Cette opération n'est pas disponible à cette adresse.",
          409: "Un conflit empêche l'enregistrement.",
          500: "Une erreur interne du serveur empêche l'opération."
        };

        const message =
          resultat?.message ||
          resultat?.detail ||
          messages[reponse.status] ||
          "L'opération a été refusée.";

        throw new Error(
         message + " (HTTP " + reponse.status + " — " + url + ")"
        );
      }

      if (resultat === null) {
        throw new Error(
          "Le serveur n'a pas renvoyé la réponse JSON attendue."
        );
      }

      return resultat;

    } finally {
      clearTimeout(delai);
    }
  }

  function afficherMessageTableau(message) {
    const ligne = document.createElement("tr");
    const cellule = document.createElement("td");

    cellule.colSpan = 7;
    cellule.className = "text-center text-muted py-4";
    cellule.textContent = message;

    ligne.appendChild(cellule);
    tbody.replaceChildren(ligne);
  }

  function ajouterCellule(ligne, valeur, classe = "") {
    const cellule = document.createElement("td");

    cellule.className = classe;
    cellule.textContent = valeur;

    ligne.appendChild(cellule);

    return cellule;
  }

  function formaterDate(valeur) {
    if (!valeur) return "—";

    const date = new Date(valeur + "T00:00:00");

    if (Number.isNaN(date.getTime())) return "—";

    return date.toLocaleDateString("fr-CA", {
      day: "numeric",
      month: "short",
      year: "numeric"
    });
  }

  function creerBouton(libelle, action, id, classe) {
    const bouton = document.createElement("button");

    bouton.type = "button";
    bouton.className = classe;
    bouton.textContent = libelle;

    bouton.dataset.action = action;
    bouton.dataset.id = String(id);

    return bouton;
  }

  function afficherProjets() {
    const requete = normaliser(recherche.value);

    const resultat = projets.filter(projet => {
      const contenu = normaliser([
        projet.codeProjet,
        projet.titre,
        projet.prenomGestionnaire,
        projet.nomGestionnaire
      ].join(" "));

      const correspondRecherche = contenu.includes(requete);

      const correspondStatut =
        !filtreStatut.value ||
        projet.statutProjet === filtreStatut.value;

      return correspondRecherche && correspondStatut;
    });

    compteur.textContent = String(resultat.length);

    resume.textContent =
      resultat.length + " affiché(s) sur " +
      projets.length + " projet(s).";

    if (resultat.length === 0) {
      afficherMessageTableau(
        projets.length === 0
          ? (portee.value === "true"
            ? "Vous n'avez encore créé aucun projet."
            : "Aucun projet enregistré.")
          : "Aucun projet ne correspond aux filtres."
      );

      return;
    }

    const fragment = document.createDocumentFragment();

    resultat.forEach(projet => {
      const ligne = document.createElement("tr");

      const celluleProjet = document.createElement("td");

      const code = document.createElement("span");
      code.className = "project-code d-block";
      code.textContent = projet.codeProjet;

      const nom = document.createElement("strong");
      nom.className = "d-block";
      nom.textContent = projet.titre;

      celluleProjet.append(code, nom);
      ligne.appendChild(celluleProjet);

      ajouterCellule(
        ligne,
        [
          projet.prenomGestionnaire,
          projet.nomGestionnaire
        ].filter(Boolean).join(" ")
      );

      const celluleStatut = document.createElement("td");
      const badge = document.createElement("span");

      const statut = statuts[projet.statutProjet];

      badge.className =
        "badge " + (statut?.classe ?? "badge-employe");

      badge.textContent = statut?.libelle ?? "Statut inconnu";

      celluleStatut.appendChild(badge);
      ligne.appendChild(celluleStatut);

      ajouterCellule(
        ligne,
        formaterDate(projet.dateDebut),
        "text-nowrap"
      );

      ajouterCellule(
        ligne,
        formaterDate(projet.dateEcheance),
        "text-nowrap"
      );

      const budget = projet.heuresEstimeesTotales;

      const celluleBudget = ajouterCellule(
        ligne,
        budget == null
          ? "—"
          : Number(budget).toLocaleString("fr-CA", {
              maximumFractionDigits: 2
            }) + " h",
        "text-nowrap"
      );

      // Heures réelles et reste du budget (L1.6).
      window.LagSuivi?.avecProjet(celluleBudget, projet.idProjet);

      const actions = document.createElement("td");
      actions.className = "text-end";

      const groupe = document.createElement("div");
      groupe.className =
        "d-flex flex-wrap justify-content-end align-items-center gap-2";

      const lienTaches = document.createElement("a");

      lienTaches.className = "btn btn-sm btn-outline-lag";

      lienTaches.href =
        "taches.html?projet=" + encodeURIComponent(projet.idProjet);

      lienTaches.textContent = "Tâches";

      groupe.appendChild(lienTaches);

      groupe.appendChild(creerBouton(
        "Consulter",
        "consulter",
        projet.idProjet,
        "btn btn-sm btn-outline-lag"
      ));

      if (projet.modifiable === true) {
        groupe.appendChild(creerBouton(
          "Modifier",
          "modifier",
          projet.idProjet,
          "btn btn-sm btn-primary"
        ));
        groupe.appendChild(creerBouton(
          "Supprimer", "supprimer-projet", projet.idProjet, "btn btn-sm btn-outline-danger"
        ));
      } else {
        const lectureSeule = document.createElement("small");
        lectureSeule.className = "text-muted";
        lectureSeule.textContent = "Lecture seule";

        groupe.appendChild(lectureSeule);
      }

      actions.appendChild(groupe);
      ligne.appendChild(actions);

      fragment.appendChild(ligne);
    });

    tbody.replaceChildren(fragment);
  }

  async function chargerProjets() {
    window.LagSuivi?.oublier();
    const numero = ++numeroChargement;

    erreurListe.classList.add("d-none");
    boutonActualiser.disabled = true;

    compteur.textContent = "—";
    resume.textContent = "Chargement…";

    afficherMessageTableau("Chargement des projets…");

    try {
      const resultat = await demanderJson(
        "/api/projets?mesProjets=" + portee.value
      );

      if (numero !== numeroChargement) return;

      if (!Array.isArray(resultat)) {
        throw new Error("La liste des projets reçue est invalide.");
      }

      projets = resultat;
      afficherProjets();

    } catch (erreur) {
      if (numero !== numeroChargement) return;

      projets = [];

      afficherErreur(erreurListe, messageErreur(erreur));
      afficherMessageTableau("Liste des projets indisponible.");

      compteur.textContent = "—";
      resume.textContent = "Chargement impossible.";

    } finally {
      if (numero === numeroChargement) {
        boutonActualiser.disabled = false;
      }
    }
  }

  function preparerFormulaire() {
    formulaire.reset();

    idModification = null;
    consultation = false;

    erreurFormulaire.classList.add("d-none");

    Object.values(champs).forEach(champ => {
      champ.disabled = false;
    });

    champs.code.readOnly = true;
    actualiserDates();

    boutonEnregistrer.classList.remove("d-none");
    boutonEnregistrer.disabled = false;
  }

  function montrerFenetre() {
    if (!window.bootstrap) {
      throw new Error(
        "Impossible d'ouvrir le formulaire : Bootstrap n'est pas chargé."
      );
    }

    bootstrap.Modal.getOrCreateInstance(
      document.getElementById("projectModal")
    ).show();
  }

  function lendemain(dateIso) {
  const date = new Date(dateIso + "T00:00:00Z");

  date.setUTCDate(date.getUTCDate() + 1);

  return date.toISOString().slice(0, 10);
}

function actualiserDates() {
  const debut = champs.debut.value;
  const fin = champs.echeance.value;

  champs.echeance.min = debut ? lendemain(debut) : "";

  champs.echeance.setCustomValidity("");

  if (debut && fin && fin <= debut) {
    champs.echeance.setCustomValidity(
      "La date de fin doit être strictement postérieure à la date de début."
    );
  }
}

  boutonNouveau.addEventListener("click", () => {
    if (enregistrementEnCours) return;

    try {
      preparerFormulaire();

      titreFenetre.textContent = "Nouveau projet";

      notice.textContent =
        "Vous deviendrez automatiquement responsable de ce projet.";

      boutonEnregistrer.textContent = "Créer le projet";

      montrerFenetre();

    } catch (erreur) {
      afficherErreur(erreurListe, messageErreur(erreur));
    }
  });

  async function ouvrirProjet(idProjet, edition) {
    const projet = await demanderJson(
      "/api/projets/" + encodeURIComponent(idProjet)
    );

    preparerFormulaire();

    consultation = !edition || projet.modifiable !== true;

    idModification = projet.idProjet;

    champs.code.value = projet.codeProjet ?? "";
    champs.nom.value = projet.titre ?? "";
    champs.budget.value = projet.heuresEstimeesTotales ?? "";
    champs.statut.value = projet.statutProjet ?? "";
    champs.debut.value = projet.dateDebut ?? "";
    champs.echeance.value = projet.dateEcheance ?? "";
    champs.description.value = projet.description ?? "";

    champs.code.readOnly = true;
    actualiserDates();

    if (consultation) {
      titreFenetre.textContent = "Détail du projet";

      notice.textContent =
        "Responsable : " +
        [
          projet.prenomGestionnaire,
          projet.nomGestionnaire
        ].filter(Boolean).join(" ") +
        ". Consultation en lecture seule.";

      Object.values(champs).forEach(champ => {
        champ.disabled = true;
      });

      boutonEnregistrer.classList.add("d-none");

    } else {
      titreFenetre.textContent = "Modifier le projet";

      notice.textContent =
        "Le code du projet est fixe et ne peut pas être modifié.";

      boutonEnregistrer.textContent = "Enregistrer les modifications";
    }

    montrerFenetre();
  }

  tbody.addEventListener("click", async event => {
    const bouton = event.target.closest("button[data-action]");

    if (!bouton || enregistrementEnCours) return;
    if (bouton.dataset.action === "supprimer-projet") {
      await window.LagSuppressionProjet.ouvrir(Number(bouton.dataset.id), id => {
        projets = projets.filter(p => p.idProjet !== id);
        afficherProjets();
        succes.textContent = "Projet supprimé. Les autres projets et les modèles sont conservés.";
        succes.classList.remove("d-none");
      });
      return;
    }

    bouton.disabled = true;
    erreurListe.classList.add("d-none");

    try {
      await ouvrirProjet(
        bouton.dataset.id,
        bouton.dataset.action === "modifier"
      );

    } catch (erreur) {
      afficherErreur(erreurListe, messageErreur(erreur));

    } finally {
      bouton.disabled = false;
    }
  });

  champs.debut.addEventListener("input", actualiserDates);
  champs.echeance.addEventListener("input", actualiserDates);

  formulaire.addEventListener("submit", async event => {
    event.preventDefault();

    if (consultation || enregistrementEnCours) return;

    actualiserDates();

    if (!formulaire.reportValidity()) return;
    const idProjet = idModification;

    const donnees = {
      codeProjet: idProjet == null
        ? null
        : champs.code.value.trim(),
      titre: champs.nom.value.trim(),
      description: champs.description.value.trim(),
      heuresEstimeesTotales: Number(champs.budget.value),
      dateDebut: champs.debut.value,
      dateEcheance: champs.echeance.value,
      statutProjet: champs.statut.value
    };

    // Aucun identifiant de gestionnaire :
    // le serveur utilise le compte connecté.
    enregistrementEnCours = true;

    boutonEnregistrer.disabled = true;
    boutonNouveau.disabled = true;

    boutonEnregistrer.textContent = "Enregistrement…";

    erreurFormulaire.classList.add("d-none");
    succes.classList.add("d-none");

    try {
      const csrf = await demanderJson("/api/csrf");

      if (!csrf.headerName || !csrf.token) {
        throw new Error(
          "Impossible de préparer l'enregistrement. Reconnecte-toi."
        );
      }

      const url = idProjet == null
        ? "/api/projets"
        : "/api/projets/" + encodeURIComponent(idProjet);

      await demanderJson(url, {
        method: idProjet == null ? "POST" : "PUT",
        headers: {
          "Content-Type": "application/json",
          [csrf.headerName]: csrf.token
        },
        body: JSON.stringify(donnees)
      });

      bootstrap.Modal.getOrCreateInstance(
        document.getElementById("projectModal")
      ).hide();

      succes.textContent = idProjet == null
        ? "Projet créé avec succès."
        : "Modifications enregistrées.";

      succes.classList.remove("d-none");

      if (idProjet == null) {
        portee.value = "true";
        recherche.value = "";
        filtreStatut.value = "";
      }

      await chargerProjets();

    } catch (erreur) {
      afficherErreur(
        erreurFormulaire,
        messageErreur(erreur)
      );

    } finally {
      enregistrementEnCours = false;

      boutonEnregistrer.disabled = false;
      boutonNouveau.disabled = false;

      boutonEnregistrer.textContent = idProjet == null
        ? "Créer le projet"
        : "Enregistrer les modifications";
    }
  });

  recherche.addEventListener("input", afficherProjets);
  filtreStatut.addEventListener("change", afficherProjets);
  portee.addEventListener("change", chargerProjets);
  boutonActualiser.addEventListener("click", chargerProjets);

  chargerProjets();
})();