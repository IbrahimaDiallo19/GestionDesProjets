(() => {
  "use strict";

  const tbody = document.getElementById("dashboardProjects");
  if (!tbody) return;

  const erreur = document.getElementById("dashboardError");
  const actualiser = document.getElementById("refreshDashboard");

  const compteurs = {
    total: document.getElementById("totalProjects"),
    actifs: document.getElementById("activeProjects"),
    attente: document.getElementById("waitingProjects"),
    completes: document.getElementById("completedProjects")
  };

  const resume = document.getElementById("dashboardSummary");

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

  let chargementEnCours = false;

  function afficherMessage(message) {
    const ligne = document.createElement("tr");
    const cellule = document.createElement("td");

    cellule.colSpan = 5;
    cellule.className = "text-center text-muted py-5";
    cellule.textContent = message;

    ligne.appendChild(cellule);
    tbody.replaceChildren(ligne);
  }

  function ajouterCellule(ligne, contenu, classe = "") {
    const cellule = document.createElement("td");

    cellule.className = classe;
    cellule.textContent = contenu;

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

  function afficherProjets(projets) {
    compteurs.total.textContent = String(projets.length);

    compteurs.actifs.textContent = String(
      projets.filter(projet => projet.statutProjet === "ACTIF").length
    );

    compteurs.attente.textContent = String(
      projets.filter(
        projet => projet.statutProjet === "EN_ATTENTE"
      ).length
    );

    compteurs.completes.textContent = String(
      projets.filter(
        projet => projet.statutProjet === "COMPLETE"
      ).length
    );

    resume.textContent =
      projets.length + " projet(s) sous votre responsabilité.";

    if (projets.length === 0) {
      afficherMessage(
        "Vous n'avez encore créé aucun projet."
      );
      return;
    }

    const fragment = document.createDocumentFragment();

    projets.forEach(projet => {
      const ligne = document.createElement("tr");

      const celluleProjet = document.createElement("td");

      const code = document.createElement("span");
      code.className = "project-code d-block";
      code.textContent = projet.codeProjet;

      const titre = document.createElement("strong");
      titre.className = "d-block";
      titre.textContent = projet.titre;

      celluleProjet.append(code, titre);
      ligne.appendChild(celluleProjet);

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
        "fw-bold text-nowrap"
      );

      // Heures réelles et reste du budget (L1.6).
      window.LagSuivi?.avecProjet(celluleBudget, projet.idProjet);

      fragment.appendChild(ligne);
    });

    tbody.replaceChildren(fragment);
  }

  async function chargerTableauDeBord() {
    if (chargementEnCours) return;

    chargementEnCours = true;
    actualiser.disabled = true;
    window.LagSuivi?.oublier();

    erreur.classList.add("d-none");
    resume.textContent = "Chargement…";

    afficherMessage("Chargement de vos projets…");

    Object.values(compteurs).forEach(element => {
      element.textContent = "—";
    });

    const controleur = new AbortController();

    const delai = setTimeout(() => {
      controleur.abort();
    }, 15000);

    try {
      const reponse = await fetch(
        "/api/projets?mesProjets=true",
        {
          credentials: "same-origin",
          cache: "no-store",
          signal: controleur.signal,
          headers: {
            Accept: "application/json"
          }
        }
      );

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
        throw new Error(
          (resultat?.message ||
            resultat?.detail ||
            "Impossible de charger les projets.") +
          " (HTTP " + reponse.status + ")"
        );
      }

      if (!Array.isArray(resultat)) {
        throw new Error(
          "La liste des projets reçue est invalide."
        );
      }

      const projets = [...resultat].sort(
        (a, b) => Number(b.idProjet) - Number(a.idProjet)
      );

      afficherProjets(projets);

    } catch (exception) {
      erreur.textContent =
        exception.name === "AbortError"
          ? "Le serveur met trop de temps à répondre. Réessaie."
          : exception instanceof TypeError
            ? "Impossible de joindre le serveur."
            : exception.message;

      erreur.classList.remove("d-none");

      afficherMessage("Liste des projets indisponible.");
      resume.textContent = "Chargement impossible.";

    } finally {
      clearTimeout(delai);

      chargementEnCours = false;
      actualiser.disabled = false;
    }
  }

  actualiser.addEventListener(
    "click",
    chargerTableauDeBord
  );

  // Recharge aussi les données lors d'un retour via le navigateur.
  window.addEventListener("pageshow", event => {
    if (event.persisted) {
      chargerTableauDeBord();
    }
  });

  chargerTableauDeBord();
})();