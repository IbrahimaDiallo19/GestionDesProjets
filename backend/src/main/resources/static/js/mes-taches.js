(() => {
  "use strict";

  const $ = id => document.getElementById(id);
  const tableau = $("myTasksBody");

  if (!tableau) return;

  const recherche = $("myTasksSearch");
  const projet = $("myTasksProject");
  const statut = $("myTasksStatus");
  const actualiser = $("myTasksRefresh");
  const erreur = $("myTasksError");
  const modal = $("myTaskModal");

  let taches = [];
  let versionListe = 0;

  // Heures saisies par l'employé, par tâche (L1.6).
  let mesHeures = null;

  function heuresEffectuees(idTache) {
    const ligne = mesHeures?.get(idTache);
    if (!mesHeures) return null;
    return ligne
      ? heures(ligne.reelles) +
        (Number(ligne.approuvees) ? " (" + heures(ligne.approuvees) + " approuvées)" : "")
      : "0 h";
  }
  let versionDetail = 0;
  let charge = false;

  const statuts = {
    ACTIVE: ["Active", "badge-actif"],
    EN_ATTENTE: ["En attente", "text-bg-warning"],
    EN_REVISION: ["En révision", "text-bg-info"],
    TERMINEE: ["Terminée", "badge-employe"]
  };

  function element(tag, classe = "", contenu = "") {
    const resultat = document.createElement(tag);
    resultat.className = classe;
    resultat.textContent = String(contenu);
    return resultat;
  }

  function texte(id, contenu) {
    $(id).textContent = String(contenu);
  }

  function afficherErreur(zone, faute) {
    zone.textContent = faute.name === "AbortError"
      ? "Le serveur met trop de temps à répondre. Actualisez la page."
      : faute instanceof TypeError
        ? "Impossible de joindre le serveur."
        : faute.message || "Une erreur est survenue.";

    zone.classList.remove("d-none");
  }

  async function demanderJson(url) {
    const controleur = new AbortController();

    const delai = setTimeout(
      () => controleur.abort(),
      15000
    );

    try {
      const reponse = await fetch(url, {
        credentials: "same-origin",
        cache: "no-store",
        headers: {
          Accept: "application/json"
        },
        signal: controleur.signal
      });

      if (reponse.redirected || reponse.status === 401) {
        throw new Error(
          "Session expirée. Reconnectez-vous."
        );
      }

      const type =
        reponse.headers.get("content-type") ?? "";

      const resultat = type.includes("application/json")
        ? await reponse.json()
        : null;

      if (!reponse.ok) {
        throw new Error(
          (
            resultat?.message ||
            resultat?.detail ||
            "Accès refusé."
          ) + " (HTTP " + reponse.status + ")"
        );
      }

      if (resultat === null) {
        throw new Error(
          "Réponse du serveur invalide."
        );
      }

      return resultat;

    } finally {
      clearTimeout(delai);
    }
  }

  function verifierTache(tache) {
    if (
      !tache ||
      !Number.isInteger(tache.idTache) ||
      tache.idTache <= 0 ||
      !Number.isInteger(tache.idProjet) ||
      tache.idProjet <= 0 ||
      typeof tache.nomTache !== "string" ||
      typeof tache.codeProjet !== "string" ||
      typeof tache.titreProjet !== "string" ||
      !Object.hasOwn(statuts, tache.statutTache) ||
      typeof tache.tacheFinale !== "boolean" ||
      typeof tache.enRetard !== "boolean" ||
      tache.heuresEstimees == null ||
      !Number.isFinite(Number(tache.heuresEstimees)) ||
      Number(tache.heuresEstimees) < 0
    ) {
      throw new Error(
        "Données de tâche invalides."
      );
    }

    return tache;
  }

  function normaliser(valeur) {
    return String(valeur ?? "")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLocaleLowerCase("fr");
  }

  function heures(valeur) {
    return Number(valeur).toLocaleString(
      "fr-CA",
      { maximumFractionDigits: 2 }
    ) + " h";
  }

  function dateFormatee(valeur) {
    if (!valeur) return "—";

    const date = new Date(
      valeur + "T00:00:00"
    );

    return Number.isNaN(date.getTime())
      ? "—"
      : date.toLocaleDateString("fr-CA");
  }

  function badge(code) {
    const definition = statuts[code];

    return element(
      "span",
      "badge " + definition[1],
      definition[0]
    );
  }

  function messageTableau(titre, precision = "") {
    const ligne = element("tr");

    const cellule = element(
      "td",
      "text-center py-5"
    );

    cellule.colSpan = 7;

    cellule.appendChild(
      element(
        "p",
        "fw-semibold mb-1",
        titre
      )
    );

    if (precision) {
      cellule.appendChild(
        element(
          "p",
          "text-muted mb-0",
          precision
        )
      );
    }

    ligne.appendChild(cellule);
    tableau.replaceChildren(ligne);
  }

  function afficher() {
    if (!charge) return;

    const terme = normaliser(
      recherche.value.trim()
    );

    const visibles = taches.filter(tache =>
      (
        !projet.value ||
        String(tache.idProjet) === projet.value
      ) &&
      (
        !statut.value ||
        tache.statutTache === statut.value
      ) &&
      normaliser([
        tache.nomTache,
        tache.description,
        tache.codeProjet,
        tache.titreProjet
      ].join(" ")).includes(terme)
    );

    texte(
      "myTasksCount",
      visibles.length + " tâche(s)"
    );

    texte(
      "myTasksFooter",
      visibles.length + " affichée(s) sur " +
      taches.length + " tâche(s) affectée(s)."
    );

    if (!taches.length) {
      messageTableau(
        "Aucune tâche pour le moment",
        "Les tâches apparaîtront ici lorsque votre gestionnaire vous les aura affectées."
      );
      return;
    }

    if (!visibles.length) {
      messageTableau(
        "Aucune tâche ne correspond à ces filtres."
      );
      return;
    }

    const fragment =
      document.createDocumentFragment();

    for (const tache of visibles) {
      const ligne = element("tr");
      const identite = element("td");

      identite.append(
        element(
          "strong",
          "d-block",
          tache.nomTache
        ),
        element(
          "small",
          "text-muted d-block",
          tache.tacheFinale
            ? "Tâche finale"
            : "Tâche parente"
        )
      );

      const celluleProjet = element("td");

      celluleProjet.append(
        element(
          "span",
          "project-code d-block",
          tache.codeProjet
        ),
        element(
          "small",
          "text-muted d-block",
          tache.titreProjet
        )
      );

      const celluleStatut = element("td");

      celluleStatut.appendChild(
        badge(tache.statutTache)
      );

      const echeance = element(
        "td",
        "text-nowrap",
        dateFormatee(tache.dateEcheance)
      );

      if (tache.enRetard) {
        echeance.appendChild(
          element(
            "small",
            "d-block text-danger",
            "En retard"
          )
        );
      }

      const estimation = element(
        "td",
        "text-nowrap",
        heures(tache.heuresEstimees)
      );

      if (!tache.tacheFinale) {
        estimation.appendChild(
          element(
            "small",
            "d-block text-muted",
            "Calculée"
          )
        );
      }

      const effectuees = element(
        "td",
        heuresEffectuees(tache.idTache) ? "text-nowrap" : "text-muted",
        heuresEffectuees(tache.idTache) ?? "—"
      );

      if (!heuresEffectuees(tache.idTache)) {
        effectuees.title =
          "Heures effectuées indisponibles";
      }

      const actions = element(
        "td",
        "text-end"
      );

      const details = element(
        "button",
        "btn btn-sm btn-outline-lag",
        "Détails"
      );

      details.type = "button";
      details.dataset.taskId =
        String(tache.idTache);

      actions.appendChild(details);

      ligne.append(
        identite,
        celluleProjet,
        celluleStatut,
        echeance,
        estimation,
        effectuees,
        actions
      );

      fragment.appendChild(ligne);
    }

    tableau.replaceChildren(fragment);
  }

  async function charger() {
    const version = ++versionListe;

    charge = false;
    taches = [];

    erreur.classList.add("d-none");

    actualiser.disabled = true;
    recherche.disabled = true;
    projet.disabled = true;
    statut.disabled = true;

    for (const id of [
      "myTasksNavCount",
      "myActiveTasks",
      "myLateTasks"
    ]) {
      texte(id, "—");
    }

    texte("myActiveHint", "Chargement…");
    texte("myLateHint", "Chargement…");
    texte("myTasksCount", "Chargement…");
    texte("myTasksFooter", "Chargement…");

    messageTableau(
      "Chargement des tâches…"
    );

    try {
      const resultat = await demanderJson(
        "/api/mes-taches"
      );

      if (version !== versionListe) {
        return;
      }

      if (!Array.isArray(resultat)) {
        throw new Error(
          "Liste des tâches invalide."
        );
      }

      try {
        mesHeures = window.LagSuivi
          ? await window.LagSuivi.mesHeures()
          : null;
      } catch {
        mesHeures = null;
      }

      if (version !== versionListe) {
        return;
      }

      const ids = new Set();

      for (const tache of resultat) {
        verifierTache(tache);

        if (ids.has(tache.idTache)) {
          throw new Error(
            "Identifiants de tâches dupliqués."
          );
        }

        ids.add(tache.idTache);
      }

      taches = [...resultat].sort((a, b) =>
        (
          a.dateEcheance || "9999-12-31"
        ).localeCompare(
          b.dateEcheance || "9999-12-31"
        ) ||
        a.nomTache.localeCompare(
          b.nomTache,
          "fr"
        ) ||
        a.idTache - b.idTache
      );

      const ancienProjet = projet.value;

      const projets = new Map(
        taches.map(
          tache => [tache.idProjet, tache]
        )
      );

      projet.replaceChildren(
        new Option(
          "Tous les projets",
          ""
        )
      );

      for (const tache of projets.values()) {
        projet.add(
          new Option(
            tache.codeProjet + " — " +
            tache.titreProjet,
            String(tache.idProjet)
          )
        );
      }

      if (
        [...projets.keys()].some(
          id => String(id) === ancienProjet
        )
      ) {
        projet.value = ancienProjet;
      }

      const actives = taches.filter(
        tache => tache.statutTache === "ACTIVE"
      ).length;

      const retards = taches.filter(
        tache => tache.enRetard
      ).length;

      texte(
        "myTasksNavCount",
        taches.length
      );

      texte("myActiveTasks", actives);
      texte("myLateTasks", retards);

      texte(
        "myActiveHint",
        "sur " + taches.length +
        " tâche(s) affectée(s)"
      );

      texte(
        "myLateHint",
        retards
          ? "Échéances dépassées"
          : "Aucune tâche en retard"
      );

      charge = true;

      recherche.disabled = !taches.length;
      projet.disabled = !taches.length;
      statut.disabled = !taches.length;

      afficher();

    } catch (faute) {
      if (version !== versionListe) {
        return;
      }

      charge = false;
      taches = [];

      afficherErreur(
        erreur,
        faute
      );

      messageTableau(
        "Liste des tâches indisponible."
      );

      texte("myTasksCount", "—");

      texte(
        "myTasksFooter",
        "Chargement impossible."
      );

      texte(
        "myActiveHint",
        "Données indisponibles"
      );

      texte(
        "myLateHint",
        "Données indisponibles"
      );

    } finally {
      if (version === versionListe) {
        actualiser.disabled = false;
      }
    }
  }

  async function ouvrirDetail(idTache) {
    const version = ++versionDetail;

    const zone = $("myTaskDetails");
    const erreurDetail = $("myTaskError");

    zone.replaceChildren();

    erreurDetail.classList.add(
      "d-none"
    );

    $("myTaskLoading").classList.remove(
      "d-none"
    );

    texte(
      "myTaskTitle",
      "Détail de la tâche"
    );

    if (!window.bootstrap) {
      afficherErreur(
        erreur,
        new Error(
          "Bootstrap n'est pas chargé."
        )
      );
      return;
    }

    bootstrap.Modal.getOrCreateInstance(
      modal
    ).show();

    try {
      // L'affectation est vérifiée à nouveau par le serveur.
      const tache = verifierTache(
        await demanderJson(
          "/api/mes-taches/" + idTache
        )
      );

      if (version !== versionDetail) {
        return;
      }

      if (tache.idTache !== idTache) {
        throw new Error(
          "Réponse de tâche invalide."
        );
      }

      texte(
        "myTaskTitle",
        tache.nomTache
      );

      const liste = element(
        "dl",
        "row mb-0"
      );

      const champs = [
        [
          "Projet",
          tache.codeProjet + " — " +
          tache.titreProjet
        ],
        [
          "Statut",
          statuts[tache.statutTache][0]
        ],
        [
          "Échéance",
          dateFormatee(tache.dateEcheance) +
          (tache.enRetard ? " · En retard" : "")
        ],
        [
          "Estimation",
          heures(tache.heuresEstimees) +
          (
            tache.tacheFinale
              ? ""
              : " · Calculée depuis les tâches finales"
          )
        ],
        [
          "Type",
          tache.tacheFinale
            ? "Tâche finale"
            : "Tâche parente"
        ],
        [
          "Heures effectuées",
          heuresEffectuees(tache.idTache) ?? "Données indisponibles"
        ],
        [
          "Description",
          tache.description ||
          "Aucune description."
        ]
      ];

      for (const [libelle, valeur] of champs) {
        const contenu = element(
          "dd",
          "col-sm-8",
          valeur
        );

        contenu.style.whiteSpace =
          "pre-wrap";

        contenu.style.overflowWrap =
          "anywhere";

        liste.append(
          element(
            "dt",
            "col-sm-4",
            libelle
          ),
          contenu
        );
      }

      zone.replaceChildren(liste);
      window.CommentairesTache.afficher(zone, idTache);

    } catch (faute) {
      if (version === versionDetail) {
        afficherErreur(
          erreurDetail,
          faute
        );
      }

    } finally {
      if (version === versionDetail) {
        $("myTaskLoading").classList.add(
          "d-none"
        );
      }
    }
  }

  recherche.addEventListener(
    "input",
    afficher
  );

  projet.addEventListener(
    "change",
    afficher
  );

  statut.addEventListener(
    "change",
    afficher
  );

  actualiser.addEventListener(
    "click",
    charger
  );

  tableau.addEventListener(
    "click",
    event => {
      const bouton = event.target.closest(
        "button[data-task-id]"
      );

      if (!bouton) return;

      const id = Number(
        bouton.dataset.taskId
      );

      if (
        Number.isInteger(id) &&
        id > 0
      ) {
        ouvrirDetail(id);
      }
    }
  );

  modal.addEventListener(
    "hidden.bs.modal",
    () => {
      versionDetail++;

      $("myTaskDetails").replaceChildren();
    }
  );

  window.addEventListener(
    "pageshow",
    event => {
      if (event.persisted) {
        charger();
      }
    }
  );

  charger();
})();