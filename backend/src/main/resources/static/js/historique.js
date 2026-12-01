(() => {
  "use strict";

  // Historique des feuilles de temps de l'employé (L1.3).

  const $ = id => document.getElementById(id);
  const tableau = $("historiqueLignes");

  if (!tableau) return;

  const recherche = $("historiqueRecherche");
  const periode = $("historiquePeriode");
  const statut = $("historiqueStatut");

  const statuts = {
    BROUILLON: ["Brouillon", "badge-brouillon"],
    SOUMISE: ["Soumise", "badge-soumise"],
    REJETEE: ["Rejetée", "badge-rejetee"],
    APPROUVEE: ["Approuvée", "badge-approuvee"]
  };

  let feuilles = [];

  function element(tag, classe = "", contenu = "") {
    const resultat = document.createElement(tag);
    resultat.className = classe;
    resultat.textContent = String(contenu);
    return resultat;
  }

  function dateCourte(iso) {
    const [a, m, j] = iso.split("-").map(Number);
    return new Date(Date.UTC(a, m - 1, j)).toLocaleDateString("fr-CA", {
      day: "numeric", month: "short", year: "numeric", timeZone: "UTC"
    });
  }

  function dateHeure(valeur) {
    if (!valeur) return "—";
    const date = new Date(valeur);
    return Number.isNaN(date.getTime())
      ? "—"
      : date.toLocaleDateString("fr-CA", { day: "numeric", month: "short", year: "numeric" });
  }

  function heures(valeur) {
    return Number(valeur).toLocaleString("fr-CA", { maximumFractionDigits: 2 }) + " h";
  }

  function normaliser(valeur) {
    return String(valeur ?? "")
      .normalize("NFD")
      .replace(/[̀-ͯ]/g, "")
      .toLocaleLowerCase("fr");
  }

  function mois(iso) {
    return iso.slice(0, 7); // AAAA-MM
  }

  function libelleMois(cle) {
    const [a, m] = cle.split("-").map(Number);
    const texte = new Date(Date.UTC(a, m - 1, 1)).toLocaleDateString("fr-CA", {
      month: "long", year: "numeric", timeZone: "UTC"
    });
    return texte.charAt(0).toUpperCase() + texte.slice(1);
  }

  function messageTableau(titre, precision = "") {
    const ligne = element("tr");
    const cellule = element("td", "text-center py-5");
    cellule.colSpan = 7;
    cellule.appendChild(element("p", "fw-semibold mb-1", titre));
    if (precision) cellule.appendChild(element("p", "text-muted mb-0", precision));
    ligne.appendChild(cellule);
    tableau.replaceChildren(ligne);
  }

  function afficher() {
    const terme = normaliser(recherche.value.trim());

    const visibles = feuilles.filter(feuille =>
      (!periode.value || mois(feuille.semaineDebut) === periode.value) &&
      (!statut.value || feuille.statutFeuille === statut.value) &&
      normaliser(feuille.codeProjet + " " + feuille.titreProjet).includes(terme)
    );

    $("historiqueCompte").textContent = visibles.length + " feuille(s)";

    const total = visibles.reduce((somme, f) => somme + Number(f.total), 0);
    $("historiquePied").textContent = visibles.length
      ? visibles.length + " feuille(s) affichée(s) sur " + feuilles.length +
        " · " + heures(total) + " au total"
      : "Aucune feuille à afficher.";

    if (!feuilles.length) {
      messageTableau(
        "Aucun historique",
        "Vos feuilles apparaîtront ici après votre première saisie d'heures."
      );
      return;
    }

    if (!visibles.length) {
      messageTableau("Aucune feuille ne correspond à ces filtres.");
      return;
    }

    const fragment = document.createDocumentFragment();

    for (const feuille of visibles) {
      const ligne = element("tr");

      const projet = element("td");
      projet.append(
        element("span", "project-code d-block", feuille.codeProjet),
        element("small", "text-muted d-block", feuille.titreProjet)
      );

      const definition = statuts[feuille.statutFeuille] ||
        [feuille.statutFeuille, "badge-brouillon"];

      const celluleStatut = element("td");
      const badge = element("span", "badge " + definition[1], definition[0]);

      if (feuille.statutFeuille === "APPROUVEE") {
        badge.prepend(Object.assign(document.createElement("i"), {
          className: "bi bi-lock me-1"
        }));
      }

      celluleStatut.appendChild(badge);

      if (feuille.statutFeuille === "REJETEE" && feuille.motifRejet) {
        const motif = element("small", "d-block text-danger mt-1", feuille.motifRejet);
        motif.style.overflowWrap = "anywhere";
        celluleStatut.appendChild(motif);
      }

      const ouvrir = element("a", "link-arrow text-nowrap", "Ouvrir ");
      ouvrir.href = "feuilles-temps.html?semaine=" + encodeURIComponent(feuille.semaineDebut) +
        "&projet=" + encodeURIComponent(feuille.idProjet);
      ouvrir.appendChild(Object.assign(document.createElement("i"), {
        className: "bi bi-chevron-right"
      }));

      const actions = element("td", "text-end");
      actions.appendChild(ouvrir);

      ligne.append(
        element("td", "cell-title text-nowrap",
          dateCourte(feuille.semaineDebut) + " — " + dateCourte(feuille.semaineFin)),
        projet,
        element("td", "fw-bold", heures(feuille.total)),
        celluleStatut,
        element("td", "text-nowrap", dateHeure(feuille.dateSoumission)),
        element("td", "text-nowrap", dateHeure(feuille.dateDecision)),
        actions
      );

      fragment.appendChild(ligne);
    }

    tableau.replaceChildren(fragment);
  }

  async function charger() {
    $("historiqueErreur").classList.add("d-none");
    messageTableau("Chargement de l'historique…");

    try {
      const reponse = await fetch("/api/feuilles/historique", {
        credentials: "same-origin",
        cache: "no-store",
        headers: { Accept: "application/json" }
      });

      if (reponse.redirected || reponse.status === 401) {
        throw new Error("Session expirée. Reconnectez-vous.");
      }

      const resultat = await reponse.json().catch(() => null);

      if (!reponse.ok) {
        throw new Error(resultat?.message || "Accès refusé (HTTP " + reponse.status + ").");
      }

      if (!Array.isArray(resultat)) {
        throw new Error("Historique invalide.");
      }

      feuilles = resultat;

      // Périodes : les mois présents dans l'historique.
      const moisPresents = [...new Set(feuilles.map(f => mois(f.semaineDebut)))];
      periode.replaceChildren(new Option("Toutes les périodes", ""));
      for (const cle of moisPresents) {
        periode.add(new Option(libelleMois(cle), cle));
      }

      recherche.disabled = periode.disabled = statut.disabled = !feuilles.length;
      afficher();

    } catch (faute) {
      const zone = $("historiqueErreur");
      zone.textContent = faute instanceof TypeError
        ? "Impossible de joindre le serveur."
        : faute.message;
      zone.classList.remove("d-none");
      messageTableau("Historique indisponible.");
      $("historiqueCompte").textContent = "—";
      $("historiquePied").textContent = "Chargement impossible.";
    }
  }

  recherche.addEventListener("input", afficher);
  periode.addEventListener("change", afficher);
  statut.addEventListener("change", afficher);

  window.addEventListener("pageshow", event => {
    if (event.persisted) charger();
  });

  charger();
})();
