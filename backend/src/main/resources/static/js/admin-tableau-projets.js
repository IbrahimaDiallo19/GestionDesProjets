(() => {
  "use strict";

  // Heures réelles sous le budget des projets (L1.6).
  const avecSuivi = (cellule, idProjet) =>
    window.LagSuivi ? window.LagSuivi.avecProjet(cellule, idProjet) : cellule;

  const $ = id => document.getElementById(id);

  if (!$("adminProjectActiveCount")) return;

  const bouton = $("refreshAdminProjects");

  const nombre = new Intl.NumberFormat("fr-CA", {
    maximumFractionDigits: 2
  });

  let chargement = false;

  function element(balise, texte, classe = "") {
    const e = document.createElement(balise);

    e.textContent = texte ?? "";
    e.className = classe;

    return e;
  }

  function etat(texte) {
    if (!$("adminProjectsRows")) return;

    const cellule = element(
      "td",
      texte,
      "text-center text-muted py-4"
    );

    cellule.colSpan = 5;

    const ligne = element("tr");
    ligne.append(cellule);

    $("adminProjectsRows").replaceChildren(ligne);
  }

  function erreur(texte = "") {
    const zone = $("adminProjectsError");

    if (zone) {
      zone.textContent = texte;
      zone.classList.toggle("d-none", !texte);
    }
  }

  async function chargerProjetsActifs() {
    window.LagSuivi?.oublier();
    if (chargement) return;

    chargement = true;

    if (bouton) bouton.disabled = true;

    erreur();

    $("adminProjectActiveCount").textContent = "—";

    if ($("adminProjectSummary")) {
      $("adminProjectSummary").textContent = "Chargement…";
    }

    etat("Chargement des projets…");

    const abort = new AbortController();

    const delai = setTimeout(
      () => abort.abort(),
      15000
    );

    try {
      const reponse = await fetch("/api/projets", {
        credentials: "same-origin",
        cache: "no-store",

        headers: {
          Accept: "application/json"
        },

        signal: abort.signal
      });

      if (
        reponse.redirected ||
        reponse.status === 401
      ) {
        throw new Error(
          "Session expirée. Reconnectez-vous."
        );
      }

      const projets = await reponse.json()
        .catch(() => null);

      if (!reponse.ok) {
        throw new Error(
          projets?.message ||
          (
            reponse.status === 403
              ? "Accès refusé aux projets."
              : `Chargement des projets impossible (HTTP ${reponse.status}).`
          )
        );
      }

      if (!Array.isArray(projets)) {
        throw new Error(
          "Réponse de la liste des projets invalide."
        );
      }

      const actifs = projets.filter(
        projet => projet.statutProjet === "ACTIF"
      );

      $("adminProjectActiveCount").textContent =
        String(actifs.length);

      if ($("adminProjectSummary")) {
        $("adminProjectSummary").textContent =
          `${projets.length} projet(s) au total`;
      }

      if (!$("adminProjectsRows")) return;

      $("adminProjectsRows").replaceChildren();

      if (!actifs.length) {
        etat("Aucun projet actif pour le moment.");
        return;
      }

      for (const projet of actifs) {
        const ligne = element("tr");

        const titre = element("td");

        titre.append(
          element(
            "small",
            projet.codeProjet,
            "text-primary d-block"
          ),

          element(
            "strong",
            projet.titre
          )
        );

        const responsable = [
          projet.prenomGestionnaire,
          projet.nomGestionnaire
        ].filter(Boolean).join(" ") || "—";

        const actions = element("td");

        const groupe = element(
          "div",
          "",
          "d-flex flex-wrap gap-2"
        );

        for (const [page, libelle] of [
          ["taches", "Tâches"],
          ["kanban", "Kanban"]
        ]) {
          const lien = element(
            "a",
            libelle,
            "btn btn-sm btn-outline-lag"
          );

          lien.href =
            `${page}.html?projet=` +
            encodeURIComponent(projet.idProjet);

          groupe.append(lien);
        }

        actions.append(groupe);

        ligne.append(
          titre,

          element(
            "td",
            responsable
          ),

          element(
            "td",
            projet.dateEcheance || "—"
          ),

          avecSuivi(element(
            "td",
            projet.heuresEstimeesTotales == null
              ? "—"
              : `${nombre.format(
                  projet.heuresEstimeesTotales
                )} h`
          ), projet.idProjet),

          actions
        );

        $("adminProjectsRows").append(ligne);
      }

    } catch (e) {
      $("adminProjectActiveCount").textContent = "—";

      if ($("adminProjectSummary")) {
        $("adminProjectSummary").textContent =
          "Chargement impossible";
      }

      etat("Liste des projets actifs indisponible.");

      erreur(
        e.name === "AbortError"
          ? "Le serveur met trop de temps à répondre. Réessayez."
          : e instanceof TypeError
            ? "Impossible de joindre le serveur."
            : e.message
      );

    } finally {
      clearTimeout(delai);

      chargement = false;

      if (bouton) bouton.disabled = false;
    }
  }

  bouton?.addEventListener(
    "click",
    chargerProjetsActifs
  );

  window.addEventListener("pageshow", evenement => {
    if (evenement.persisted) {
      void chargerProjetsActifs();
    }
  });

  void chargerProjetsActifs();
})();