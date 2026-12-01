// Heures réelles et écarts dans les écrans existants (L1.6).
// Petit module commun : chaque page ajoute une ligne sous ses estimations,
// sans changer ses propres tableaux. En cas d'erreur, rien n'est ajouté.
window.LagSuivi = (() => {
  "use strict";

  const caches = new Map();

  function format(valeur) {
    return Number(valeur ?? 0).toLocaleString(
      "fr-CA",
      { maximumFractionDigits: 2 }
    ) + " h";
  }

  function formatEcart(valeur) {
    const nombre = Number(valeur ?? 0);
    if (nombre === 0) return "0 h";
    return (nombre > 0 ? "+" : "−") + format(Math.abs(nombre));
  }

  async function lire(url) {
    if (!caches.has(url)) {
      const promesse = fetch(url, {
        credentials: "same-origin",
        cache: "no-store",
        headers: { Accept: "application/json" }
      }).then(async reponse => {
        if (!reponse.ok || reponse.redirected) {
          throw new Error("Heures indisponibles (HTTP " + reponse.status + ").");
        }
        return reponse.json();
      });

      caches.set(url, promesse);
      // Une erreur ne doit pas rester en cache.
      promesse.catch(() => caches.delete(url));
    }

    return caches.get(url);
  }

  /** Oublie les données : à appeler avant chaque rechargement de la page. */
  function oublier() {
    caches.clear();
  }

  /** Map idProjet → heures du projet. */
  async function projets(mesProjets = false) {
    const liste = await lire("/api/suivi/projets?mesProjets=" + Boolean(mesProjets));
    return new Map(liste.map(projet => [projet.idProjet, projet]));
  }

  /** { projet, taches : Map idTache → heures } */
  async function projet(idProjet) {
    const detail = await lire("/api/suivi/projets/" + encodeURIComponent(idProjet));
    return {
      projet: detail.projet,
      taches: new Map(detail.taches.map(tache => [tache.idTache, tache]))
    };
  }

  /** Map idTache → heures de l'employé connecté. */
  async function mesHeures() {
    const liste = await lire("/api/saisies/par-tache");
    return new Map(liste.map(ligne => [ligne.idTache, ligne]));
  }

  function ligne(texte, classe) {
    const petit = document.createElement("small");
    petit.className = "d-block " + classe;
    petit.dataset.suivi = "1";
    petit.textContent = texte;
    return petit;
  }

  function remplacer(cellule, element) {
    cellule.querySelector("[data-suivi]")?.remove();
    if (element) cellule.appendChild(element);
  }

  /** Ajoute « X h réelles · écart » sous le budget d'un projet. */
  function avecProjet(cellule, idProjet, mesProjets = false) {
    projets(mesProjets)
      .then(carte => {
        const suivi = carte.get(Number(idProjet));
        if (!suivi) return;

        const ecart = Number(suivi.ecartBudget);
        const texte = format(suivi.reelles) + " réelles · " + (
          ecart > 0
            ? "dépassement de " + format(ecart)
            : format(-ecart) + " restantes"
        );

        remplacer(cellule, ligne(texte, ecart > 0 ? "text-danger fw-semibold" : "text-muted fw-normal"));
      })
      .catch(() => {});

    return cellule;
  }

  /** Ajoute « X h réelles · écart » sous l'estimation d'une tâche. */
  function avecTache(cellule, idProjet, idTache) {
    projet(idProjet)
      .then(detail => {
        const suivi = detail.taches.get(Number(idTache));
        if (!suivi) return;

        const ecart = Number(suivi.ecart);
        const texte = format(suivi.reelles) + " réelles" +
          (Number(suivi.reelles) || ecart > 0 ? " · écart " + formatEcart(ecart) : "");

        remplacer(cellule, ligne(texte, ecart > 0 ? "text-danger fw-semibold" : "text-muted fw-normal"));
      })
      .catch(() => {});

    return cellule;
  }

  /** Ajoute le total réel du projet sous une carte statistique. */
  function totalProjet(element, idProjet) {
    projet(idProjet)
      .then(detail => {
        const suivi = detail.projet;
        const ecart = Number(suivi.ecart);

        remplacer(element, ligne(
          format(suivi.reelles) + " réelles (" + format(suivi.approuvees) +
            " approuvées) · écart " + formatEcart(ecart),
          "stat-hint " + (ecart > 0 ? "text-danger" : "")
        ));
      })
      .catch(() => {});

    return element;
  }

  return {
    oublier,
    projets,
    projet,
    mesHeures,
    format,
    formatEcart,
    avecProjet,
    avecTache,
    totalProjet
  };
})();

// Compteur « Approbation des feuilles » du menu gestionnaire (L1.6).
(() => {
  "use strict";

  // Le lien du menu, pas le logo (qui peut pointer vers la même page).
  const compteur = document.querySelector(
    '.sidebar a.nav-link[href="approbation.html"] .nav-count'
  );

  if (!compteur) return;

  fetch("/api/approbations/compteur", {
    credentials: "same-origin",
    cache: "no-store",
    headers: { Accept: "application/json" }
  })
    .then(reponse => reponse.ok ? reponse.json() : null)
    .then(resultat => {
      if (Number.isInteger(resultat?.soumises)) {
        compteur.textContent = String(resultat.soumises);
        compteur.classList.toggle("bg-warning", resultat.soumises > 0);
        compteur.classList.toggle("text-dark", resultat.soumises > 0);
      }
    })
    .catch(() => {});
})();

// Compteur « Mes tâches » du menu employé, sur toutes les pages (L1.6).
// La page Mes tâches met déjà à jour son propre compteur.
(() => {
  "use strict";

  if (document.getElementById("myTasksNavCount")) return;

  // Le lien du menu, pas le logo « LAG Projets » qui pointe aussi vers mes-taches.html.
  const compteur = document.querySelector(
    '.sidebar a.nav-link[href="mes-taches.html"] .nav-count'
  );

  if (!compteur) return;

  compteur.textContent = "—";

  fetch("/api/mes-taches", {
    credentials: "same-origin",
    cache: "no-store",
    headers: { Accept: "application/json" }
  })
    .then(reponse => reponse.ok ? reponse.json() : null)
    .then(taches => {
      compteur.textContent = Array.isArray(taches)
        ? String(taches.length)
        : "—";
    })
    .catch(() => {
      compteur.textContent = "—";
    });
})();
