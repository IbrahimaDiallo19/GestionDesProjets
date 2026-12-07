(() => {
  "use strict";

  const $ = id => document.getElementById(id);
  const formulaire = $("taskForm");

  if (!formulaire) return;

  const selecteur = $("taskProject");
  const tableau = $("tasksBody");
  const erreurListe = $("taskListError");
  const erreurFormulaire = $("taskFormError");
  const succes = $("taskSuccess");
  const nouveau = $("newTask");
  const actualiser = $("refreshTasks");
  const enregistrer = $("saveTask");
  const zoneEmployes = $("taskEmployees");
  const aideEmployes = $("taskEmployeesHelp");
  const modal = $("taskModal");

  if (!zoneEmployes || !aideEmployes) {
    afficherErreur(erreurListe, new Error(
      "Le bloc Employés affectés manque dans la fenêtre des tâches."
    ));
    return;
  }

  const champs = {
    nom: $("tName"),
    parent: $("tParent"),
    statut: $("tStatus"),
    heures: $("tHours"),
    echeance: $("tDeadline"),
    description: $("tDescription")
  };

  let aideDate = $("taskDeadlineHelp");

  if (!aideDate) {
    aideDate = document.createElement("small");
    aideDate.id = "taskDeadlineHelp";
    aideDate.className = "text-muted d-block mt-1";

    champs.echeance.insertAdjacentElement(
      "afterend",
      aideDate
    );
  }

  champs.echeance.setAttribute(
    "aria-describedby",
    "taskDeadlineHelp"
  );

  const statuts = {
    ACTIVE: ["Active", "badge-actif"],
    EN_ATTENTE: ["En attente", "text-bg-warning"],
    EN_REVISION: ["En révision", "text-bg-info"],
    TERMINEE: ["Terminée", "badge-employe"]
  };

  let projets = [];
  let courant = null;
  let taches = [];
  let ordre = [];
  let listeChargee = false;
  let sauvegarde = false;
  let ouverture = false;
  let version = 0;
  let projetFormulaire = null;
  let tacheEdition = null;
  let fermetureAutorisee = false;

  function texte(id, valeur) {
    const element = $(id);

    if (element) {
      element.textContent = String(valeur);
    }
  }

  function element(tag, classe = "", contenu = "") {
    const resultat = document.createElement(tag);
    resultat.className = classe;
    resultat.textContent = contenu;
    return resultat;
  }

  function afficherErreur(zone, erreur) {
    zone.textContent = erreur.name === "AbortError"
      ? "Le serveur met trop de temps à répondre."
      : erreur instanceof TypeError
        ? "Impossible de joindre le serveur."
        : erreur.message || "Une erreur est survenue.";

    zone.classList.remove("d-none");
  }

  async function demanderJson(url, options = {}) {
    const controleur = new AbortController();

    const delai = setTimeout(
      () => controleur.abort(),
      15000
    );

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
          "Session expirée. Reconnecte-toi."
        );
      }

      const type =
        reponse.headers.get("content-type") ?? "";

      let resultat = null;

      if (type.includes("application/json")) {
        resultat = await reponse.json();
      }

      if (!reponse.ok) {
        throw new Error(
          (
            resultat?.message ||
            resultat?.detail ||
            "Opération refusée."
          ) + " (HTTP " + reponse.status + ")"
        );
      }

      if (resultat === null) {
        throw new Error("Réponse JSON attendue.");
      }

      return resultat;

    } finally {
      clearTimeout(delai);
    }
  }

  function listeEmployes(resultat) {
    if (!Array.isArray(resultat)) {
      throw new Error(
        "Liste des employés invalide."
      );
    }

    const ids = new Set();

    for (const employe of resultat) {
      if (
        !Number.isInteger(employe.idUtilisateur) ||
        employe.idUtilisateur <= 0 ||
        ids.has(employe.idUtilisateur)
      ) {
        throw new Error(
          "Identifiants des employés invalides."
        );
      }

      ids.add(employe.idUtilisateur);
    }

    return resultat;
  }

  async function chargerEmployes(idProjet, idTache) {
    zoneEmployes.replaceChildren(
      element(
        "p",
        "text-muted mb-0",
        "Chargement des employés…"
      )
    );

    aideEmployes.textContent = "";

    const base = "/api/projets/" + idProjet;

    const [disponibles, affectes] = await Promise.all([
      demanderJson(
        base + "/employes-disponibles"
      ).then(listeEmployes),

      idTache == null
        ? Promise.resolve([])
        : demanderJson(
            base + "/taches/" + idTache + "/affectations"
          ).then(listeEmployes)
    ]);

    const disponiblesParId = new Map(
      disponibles.map(
        employe => [employe.idUtilisateur, employe]
      )
    );

    const tous = new Map(disponiblesParId);

    const selection = new Set(
      affectes.map(
        employe => employe.idUtilisateur
      )
    );

    for (const employe of affectes) {
      if (!tous.has(employe.idUtilisateur)) {
        tous.set(
          employe.idUtilisateur,
          employe
        );
      }
    }

    const fragment = document.createDocumentFragment();

    const tries = [...tous.values()].sort((a, b) =>
      (a.prenom + " " + a.nom).localeCompare(
        b.prenom + " " + b.nom,
        "fr",
        { sensitivity: "base" }
      )
    );

    for (const employe of tries) {
      const disponible =
        disponiblesParId.has(employe.idUtilisateur) &&
        employe.estActif === true;

      const ligne = element(
        "div",
        "form-check mb-2"
      );

      const choix = element(
        "input",
        "form-check-input"
      );

      choix.type = "checkbox";
      choix.id = "taskEmployee-" + employe.idUtilisateur;
      choix.value = String(employe.idUtilisateur);
      choix.dataset.employee = "";
      choix.dataset.disponible = String(disponible);

      choix.checked = selection.has(
        employe.idUtilisateur
      );

      const etiquette = element(
        "label",
        "form-check-label"
      );

      etiquette.htmlFor = choix.id;

      etiquette.append(
        element(
          "span",
          "d-block",
          employe.prenom + " " + employe.nom
        ),
        element(
          "small",
          "d-block text-muted",
          employe.courriel
        )
      );

      if (!disponible) {
        etiquette.appendChild(
          element(
            "small",
            "d-block text-danger",
            "Compte indisponible : décochez-le pour retirer cette affectation."
          )
        );
      }

      ligne.append(
        choix,
        etiquette
      );

      fragment.appendChild(ligne);
    }

    if (!tries.length) {
      fragment.appendChild(
        element(
          "p",
          "text-muted mb-0",
          "Aucun employé actif disponible."
        )
      );
    }

    zoneEmployes.replaceChildren(fragment);
    compterEmployes();
  }

  function compterEmployes() {
    const nombre = zoneEmployes.querySelectorAll(
      "input[data-employee]:checked"
    ).length;

    aideEmployes.textContent =
      nombre + " employé(s) sélectionné(s). " +
      "Décochez tous les employés pour laisser la tâche sans affectation.";
  }

  function selectionEmployes() {
    return [
      ...zoneEmployes.querySelectorAll(
        "input[data-employee]:checked"
      )
    ].map(choix => {
      if (choix.dataset.disponible !== "true") {
        throw new Error(
          "Décochez les comptes indisponibles avant d'enregistrer."
        );
      }

      return Number(choix.value);
    });
  }

  function heures(valeur) {
    return Number(valeur ?? 0).toLocaleString(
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

  function aujourdhuiQuebec() {
    const parties = new Intl.DateTimeFormat(
      "fr-CA",
      {
        timeZone: "America/Toronto",
        year: "numeric",
        month: "2-digit",
        day: "2-digit"
      }
    ).formatToParts(new Date());

    const partie = type =>
      parties.find(
        item => item.type === type
      ).value;

    return (
      partie("year") + "-" +
      partie("month") + "-" +
      partie("day")
    );
  }

  function indexer() {
    const index = new Map(
      taches.map(
        tache => [tache.idTache, tache]
      )
    );

    const enfants = new Map();

    if (index.size !== taches.length) {
      throw new Error(
        "Identifiants de tâches dupliqués."
      );
    }

    for (const tache of taches) {
      const parent = tache.idTacheParente ?? null;

      if (parent !== null && !index.has(parent)) {
        throw new Error(
          "Une tâche parente est introuvable."
        );
      }

      if (!enfants.has(parent)) {
        enfants.set(parent, []);
      }

      enfants.get(parent).push(tache);
    }

    return {
      index,
      enfants
    };
  }

  function ordonner() {
    const { enfants } = indexer();

    const pile = (enfants.get(null) ?? [])
      .map(tache => ({
        tache,
        niveau: 0,
        ancetreFerme: false
      }))
      .reverse();

    const resultat = [];
    const visites = new Set();

    while (pile.length) {
      const item = pile.pop();

      if (visites.has(item.tache.idTache)) {
        throw new Error(
          "Boucle dans la hiérarchie."
        );
      }

      visites.add(item.tache.idTache);

      const brancheFermee =
        item.ancetreFerme ||
        item.tache.statutTache === "TERMINEE";

      resultat.push({
        ...item,
        brancheFermee
      });

      const enfantsDirects =
        enfants.get(item.tache.idTache) ?? [];

      for (
        let i = enfantsDirects.length - 1;
        i >= 0;
        i--
      ) {
        pile.push({
          tache: enfantsDirects[i],
          niveau: item.niveau + 1,
          ancetreFerme: brancheFermee
        });
      }
    }

    if (resultat.length !== taches.length) {
      throw new Error(
        "La hiérarchie est invalide."
      );
    }

    return resultat;
  }

  function descendants(id) {
    const { enfants } = indexer();

    const pile = [
      ...(enfants.get(id) ?? [])
    ];

    const resultat = [];
    const visites = new Set([id]);

    while (pile.length) {
      const tache = pile.pop();

      if (visites.has(tache.idTache)) {
        throw new Error(
          "Boucle dans la hiérarchie."
        );
      }

      visites.add(tache.idTache);
      resultat.push(tache);

      for (
        const enfant of enfants.get(tache.idTache) ?? []
      ) {
        pile.push(enfant);
      }
    }

    return resultat;
  }

  function actualiserEcheance() {
    const champ = champs.echeance;
    champ.setCustomValidity("");

    try {
      const minimum = aujourdhuiQuebec();

      let maximum =
        courant?.dateEcheance || "9999-12-31";

      const { index } = indexer();
      const visites = new Set();

      let id = champs.parent.value
        ? Number(champs.parent.value)
        : null;

      while (id !== null) {
        if (visites.has(id) || !index.has(id)) {
          throw new Error(
            "Hiérarchie des parents invalide."
          );
        }

        visites.add(id);

        const parent = index.get(id);

        if (
          parent.dateEcheance &&
          parent.dateEcheance < maximum
        ) {
          maximum = parent.dateEcheance;
        }

        id = parent.idTacheParente ?? null;
      }

      const ancienneDate =
        tacheEdition?.dateEcheance ?? "";

      // Une échéance existante inchangée reste autorisée.
      if (
        tacheEdition &&
        champ.value === ancienneDate
      ) {
        champ.min = "";
        champ.max = "";

        aideDate.textContent =
          "Échéance existante conservée. Une nouvelle date doit être " +
          "comprise entre " + minimum + " et " + maximum + ".";

        return;
      }

      champ.min = minimum;
      champ.max = maximum;

      aideDate.textContent =
        maximum < minimum
          ? "Aucune nouvelle échéance disponible : corrigez le planning du projet ou des parents."
          : "Facultative. Date autorisée du " +
            minimum + " au " + maximum + ".";

      if (!champ.value) return;

      if (champ.value < minimum) {
        champ.setCustomValidity(
          "Une nouvelle échéance ne peut pas être dans le passé."
        );
        return;
      }

      if (champ.value > maximum) {
        champ.setCustomValidity(
          "L'échéance ne peut pas dépasser le " + maximum + "."
        );
        return;
      }

      if (tacheEdition) {
        const enfant = descendants(
          tacheEdition.idTache
        ).find(tache =>
          tache.dateEcheance &&
          tache.dateEcheance > champ.value
        );

        if (enfant) {
          champ.setCustomValidity(
            "La sous-tâche « " + enfant.nomTache +
            " » expire le " + enfant.dateEcheance +
            ". Corrigez son échéance avant celle du parent."
          );
        }
      }

    } catch (erreur) {
      aideDate.textContent = erreur.message;
      champ.setCustomValidity(erreur.message);
    }
  }

  function messageTableau(message) {
    const ligne = element("tr");

    const cellule = element(
      "td",
      "text-center text-muted py-4",
      message
    );

    cellule.colSpan = 5;

    ligne.appendChild(cellule);
    tableau.replaceChildren(ligne);
  }

  function afficherTaches() {
    ordre = ordonner();

    const finales = taches.filter(
      tache => tache.tacheFinale
    );

    const terminees = finales.filter(
      tache => tache.statutTache === "TERMINEE"
    );

    const total = finales.reduce(
      (somme, tache) =>
        somme + Math.round(
          Number(tache.heuresEstimees ?? 0) * 100
        ),
      0
    );

    texte("taskTotal", taches.length);
    texte("taskLeaves", finales.length);
    texte("taskHours", heures(total / 100));

    // Heures réelles du projet sous l'estimation totale (L1.6).
    window.LagSuivi?.totalProjet($("taskHours").parentElement, courant.idProjet);

    texte(
      "taskProgress",
      finales.length
        ? (
            Math.round(
              terminees.length * 1000 / finales.length
            ) / 10
          ).toLocaleString("fr-CA") + " %"
        : "N/A"
    );

    texte(
      "taskSummary",
      taches.length +
      " tâche(s) et sous-tâche(s), dont " +
      finales.length +
      " tâche(s) finale(s)."
    );

    if (!taches.length) {
      messageTableau(
        "Ce projet ne contient encore aucune tâche."
      );
      return;
    }

    const fragment =
      document.createDocumentFragment();

    for (
      const { tache, niveau, brancheFermee } of ordre
    ) {
      const ligne = element("tr");
      const identite = element("td");

      identite.style.paddingInlineStart =
        (16 + Math.min(niveau, 8) * 16) + "px";

      identite.append(
        element(
          "strong",
          "d-block",
          tache.nomTache
        ),
        element(
          "small",
          "d-block text-muted",
          "Niveau " + (niveau + 1) +
          (
            tache.tacheFinale
              ? " · Tâche finale"
              : " · Tâche parente"
          )
        )
      );

      if (tache.description) {
        const description = element(
          "small",
          "d-block text-muted",
          tache.description
        );

        description.style.maxWidth = "28rem";
        description.style.whiteSpace = "normal";

        identite.appendChild(description);
      }

      const statut =
        statuts[tache.statutTache];

      const celluleStatut = element("td");

      celluleStatut.appendChild(
        element(
          "span",
          "badge " +
          (statut?.[1] ?? "badge-employe"),
          statut?.[0] ?? "Statut inconnu"
        )
      );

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

      // Heures réelles et écart de la tâche (L1.6).
      window.LagSuivi?.avecTache(estimation, courant.idProjet, tache.idTache);

      const actions = element(
        "td",
        "text-end"
      );

      const groupe = element(
        "div",
        "d-flex flex-wrap justify-content-end gap-2"
      );

      const discussion=element("button","btn btn-sm btn-outline-lag","Commentaires");
      discussion.type="button";discussion.dataset.action="commentaires";discussion.dataset.id=String(tache.idTache);groupe.appendChild(discussion);
      if (
        courant.modifiable &&
        tache.modifiable
      ) {
        const modifier = element(
          "button",
          "btn btn-sm btn-primary",
          "Modifier"
        );

        modifier.type = "button";
        modifier.dataset.action = "modifier";
        modifier.dataset.id =
          String(tache.idTache);

        groupe.appendChild(modifier);

        if (!brancheFermee) {
          const ajouter = element(
            "button",
            "btn btn-sm btn-outline-lag",
            "Ajouter une sous-tâche"
          );

          ajouter.type = "button";
          ajouter.dataset.action = "enfant";
          ajouter.dataset.id =
            String(tache.idTache);

          groupe.appendChild(ajouter);
        }

      } else {
        groupe.appendChild(
          element(
            "small",
            "text-muted",
            "Lecture seule"
          )
        );
      }

      actions.appendChild(groupe);

      ligne.append(
        identite,
        celluleStatut,
        estimation,
        element(
          "td",
          "text-nowrap",
          dateFormatee(tache.dateEcheance)
        ),
        actions
      );

      fragment.appendChild(ligne);
    }

    tableau.replaceChildren(fragment);
  }

  async function chargerTaches() {
    window.LagSuivi?.oublier();
    const numero = ++version;

    courant = projets.find(
      projet =>
        String(projet.idProjet) === selecteur.value
    ) ?? null;

    listeChargee = false;
    nouveau.disabled = true;
    actualiser.disabled = true;

    erreurListe.classList.add("d-none");

    for (const id of [
      "taskTotal",
      "taskLeaves",
      "taskHours",
      "taskProgress"
    ]) {
      texte(id, "—");
    }

    if (!courant) {
      messageTableau(
        "Choisissez un projet."
      );
      return;
    }

    const idProjet = courant.idProjet;

    texte(
      "taskProjectInfo",
      courant.codeProjet + " — " + courant.titre
    );

    texte(
      "taskPermission",
      courant.modifiable
        ? "Vous pouvez créer et modifier les tâches de ce projet."
        : "Projet d'un autre gestionnaire : lecture seule."
    );

    const adresse = new URL(location.href);

    adresse.searchParams.set(
      "projet",
      String(idProjet)
    );

    history.replaceState(
      null,
      "",
      adresse
    );

    messageTableau(
      "Chargement des tâches…"
    );

    try {
      const resultat = await demanderJson(
        "/api/projets/" + idProjet + "/taches"
      );

      if (numero !== version) return;

      if (!Array.isArray(resultat)) {
        throw new Error(
          "Liste des tâches invalide."
        );
      }

      taches = [...resultat].sort(
        (a, b) => a.idTache - b.idTache
      );

      afficherTaches();
      listeChargee = true;

    } catch (erreur) {
      if (numero !== version) return;

      taches = [];
      ordre = [];

      afficherErreur(
        erreurListe,
        erreur
      );

      messageTableau(
        "Liste des tâches indisponible."
      );

      texte(
        "taskSummary",
        "Chargement impossible."
      );

    } finally {
      if (numero === version) {
        actualiser.disabled = sauvegarde;

        nouveau.disabled =
          sauvegarde ||
          !listeChargee ||
          !courant.modifiable;
      }
    }
  }

  async function ouvrirFormulaire(mode, id = null) {
    if (
      sauvegarde ||
      ouverture ||
      modal.classList.contains("show") ||
      !courant?.modifiable
    ) {
      return;
    }

    ouverture = true;
    selecteur.disabled = true;

    const idProjet = courant.idProjet;

    try {
      // Recharge les données avant de préparer le formulaire.
      await chargerTaches();

      if (
        !listeChargee ||
        courant.idProjet !== idProjet
      ) {
        return;
      }

      formulaire.reset();
      erreurFormulaire.classList.add("d-none");

      projetFormulaire = idProjet;
      tacheEdition = null;

      champs.parent.disabled = false;
      champs.heures.disabled = false;

      champs.parent.replaceChildren(
        new Option(
          "Aucune : tâche principale",
          ""
        )
      );

      if (mode === "modifier") {
        tacheEdition = taches.find(
          tache => tache.idTache === id
        );

        if (
          !tacheEdition ||
          !tacheEdition.modifiable
        ) {
          throw new Error(
            "Cette tâche ne peut pas être modifiée."
          );
        }

        const parent = taches.find(
          tache =>
            tache.idTache ===
            tacheEdition.idTacheParente
        );

        if (parent) {
          champs.parent.add(
            new Option(
              parent.nomTache,
              String(parent.idTache)
            )
          );
        }

        champs.parent.value =
          tacheEdition.idTacheParente == null
            ? ""
            : String(tacheEdition.idTacheParente);

        champs.parent.disabled = true;

        champs.nom.value =
          tacheEdition.nomTache;

        champs.description.value =
          tacheEdition.description ?? "";

        champs.statut.value =
          tacheEdition.statutTache;

        champs.heures.value =
          tacheEdition.heuresEstimees ?? 0;

        champs.echeance.value =
          tacheEdition.dateEcheance ?? "";

        champs.heures.disabled =
          !tacheEdition.tacheFinale;

        texte(
          "taskModalTitle",
          "Modifier la tâche"
        );

        enregistrer.textContent =
          "Enregistrer les modifications";

      } else {
        for (const item of ordre) {
          if (item.brancheFermee) continue;

          champs.parent.add(
            new Option(
              "Niveau " + (item.niveau + 1) +
              " · " + item.tache.nomTache +
              " · #" + item.tache.idTache,
              String(item.tache.idTache)
            )
          );
        }

        champs.parent.value =
          mode === "enfant"
            ? String(id)
            : "";

        if (
          mode === "enfant" &&
          champs.parent.value !== String(id)
        ) {
          throw new Error(
            "Cette branche doit être rouverte d'abord."
          );
        }

        texte(
          "taskModalTitle",
          mode === "enfant"
            ? "Nouvelle sous-tâche"
            : "Nouvelle tâche"
        );

        enregistrer.textContent =
          "Créer la tâche";
      }

      texte(
        "taskFormProject",
        courant.codeProjet + " — " + courant.titre +
        (
          tacheEdition
            ? " · Le projet et la tâche parente sont conservés."
            : ""
        )
      );

      await chargerEmployes(
        idProjet,
        tacheEdition?.idTache ?? null
      );

      if (courant?.idProjet !== idProjet) {
        return;
      }

      actualiserEcheance();

      if (!window.bootstrap) {
        throw new Error(
          "Bootstrap n'est pas chargé."
        );
      }

      bootstrap.Modal.getOrCreateInstance(
        $("taskModal")
      ).show();

    } catch (erreur) {
      afficherErreur(
        erreurListe,
        erreur
      );

    } finally {
      ouverture = false;

      selecteur.disabled =
        sauvegarde ||
        projets.length === 0;
    }
  }

  formulaire.addEventListener(
    "submit",
    async event => {
      event.preventDefault();

      if (sauvegarde) return;

      actualiserEcheance();

      if (!formulaire.reportValidity()) {
        return;
      }

      if (
        !projetFormulaire ||
        !courant?.modifiable
      ) {
        return;
      }

      const edition =
        tacheEdition !== null;

      const idTache =
        tacheEdition?.idTache;

      const idProjet =
        projetFormulaire;

      const donnees = {
        nomTache: champs.nom.value.trim(),
        description: champs.description.value.trim(),
        statutTache: champs.statut.value,

        heuresEstimees: champs.heures.disabled
          ? null
          : Number(champs.heures.value),

        dateEcheance:
          champs.echeance.value || null
      };

      erreurFormulaire.classList.add("d-none");

      try {
        const idEmployes =
          selectionEmployes();

        if (edition) {
          donnees.confirmerFermeture = false;

          const fermetureParent =
            !tacheEdition.tacheFinale &&
            tacheEdition.statutTache !== "TERMINEE" &&
            donnees.statutTache === "TERMINEE";

          if (fermetureParent) {
            const finales = descendants(
              idTache
            ).filter(
              tache => tache.tacheFinale
            );

            if (
              !finales.length ||
              finales.some(
                tache =>
                  tache.statutTache !== "TERMINEE"
              )
            ) {
              throw new Error(
                "Terminez toutes les tâches finales de cette branche avant de fermer le parent."
              );
            }

            const confirmation = window.confirm(
              "Toutes les tâches finales de cette branche sont terminées.\n\n" +
              "Confirmer la fermeture de « " +
              donnees.nomTache + " » ?"
            );

            if (!confirmation) return;

            donnees.confirmerFermeture = true;
          }

        } else {
          donnees.idTacheParente =
            champs.parent.value
              ? Number(champs.parent.value)
              : null;
        }

        sauvegarde = true;
        enregistrer.disabled = true;
        nouveau.disabled = true;
        actualiser.disabled = true;
        selecteur.disabled = true;

        enregistrer.textContent =
          "Enregistrement…";

        succes.classList.add("d-none");

        const csrf = await demanderJson(
          "/api/csrf"
        );

        if (
          !csrf.headerName ||
          !csrf.token
        ) {
          throw new Error(
            "Session expirée. Reconnecte-toi."
          );
        }

        const url =
          "/api/projets/" + idProjet + "/taches" +
          (edition ? "/" + idTache : "") +
          "/avec-affectations";

        const resultat = await demanderJson(
          url,
          {
            method: edition ? "PUT" : "POST",

            headers: {
              "Content-Type": "application/json",
              [csrf.headerName]: csrf.token
            },

            body: JSON.stringify({
              tache: donnees,
              idEmployes
            })
          }
        );

        fermetureAutorisee = true;

        try {
          bootstrap.Modal.getOrCreateInstance(
            modal
          ).hide();

        } finally {
          fermetureAutorisee = false;
        }

        succes.textContent =
          "Tâche « " + resultat.nomTache + " » " +
          (edition ? "modifiée" : "créée") +
          " avec " + idEmployes.length +
          " employé(s) affecté(s).";

        succes.classList.remove("d-none");

        await chargerTaches();

      } catch (erreur) {
        afficherErreur(
          erreurFormulaire,
          erreur
        );

      } finally {
        sauvegarde = false;
        enregistrer.disabled = false;

        enregistrer.textContent = edition
          ? "Enregistrer les modifications"
          : "Créer la tâche";

        selecteur.disabled =
          projets.length === 0;

        actualiser.disabled =
          !courant;

        nouveau.disabled =
          !listeChargee ||
          !courant?.modifiable;
      }
    }
  );

  zoneEmployes.addEventListener(
    "change",
    compterEmployes
  );

  modal.addEventListener(
    "hide.bs.modal",
    event => {
      if (
        sauvegarde &&
        !fermetureAutorisee
      ) {
        event.preventDefault();
      }
    }
  );

  nouveau.addEventListener(
    "click",
    () => {
      ouvrirFormulaire("creer");
    }
  );

  tableau.addEventListener(
    "click",
    event => {
      const bouton = event.target.closest(
        "button[data-action]"
      );

      if (!bouton) return;

      if(bouton.dataset.action === "commentaires"){
        const id=Number(bouton.dataset.id);const tache=taches.find(t=>t.idTache===id);
        window.CommentairesTache.ouvrir(id,tache?.nomTache);return;
      }
      ouvrirFormulaire(
        bouton.dataset.action,
        Number(bouton.dataset.id)
      );
    }
  );

  selecteur.addEventListener(
    "change",
    () => {
      succes.classList.add("d-none");
      chargerTaches();
    }
  );

  actualiser.addEventListener(
    "click",
    () => {
      if (!sauvegarde) {
        chargerTaches();
      }
    }
  );

  champs.parent.addEventListener(
    "change",
    actualiserEcheance
  );

  champs.echeance.addEventListener(
    "input",
    actualiserEcheance
  );

  champs.echeance.addEventListener(
    "focus",
    actualiserEcheance
  );

  async function initialiser() {
    nouveau.disabled = true;
    actualiser.disabled = true;
    selecteur.disabled = true;

    try {
      const resultat = await demanderJson(
        "/api/projets"
      );

      if (!Array.isArray(resultat)) {
        throw new Error(
          "Liste des projets invalide."
        );
      }

      projets = resultat;
      selecteur.replaceChildren();

      if (!projets.length) {
        courant = null;

        selecteur.add(
          new Option(
            "Aucun projet disponible",
            ""
          )
        );

        messageTableau(
          "Créez d'abord un projet."
        );

        texte(
          "taskProjectInfo",
          "Aucun projet disponible."
        );

        texte("taskPermission", "");
        texte("taskSummary", "Aucun projet.");
        texte("taskTotal", 0);
        texte("taskLeaves", 0);
        texte("taskHours", "0 h");
        texte("taskProgress", "N/A");

        return;
      }

      for (const projet of projets) {
        selecteur.add(
          new Option(
            projet.codeProjet + " — " + projet.titre +
            (
              projet.modifiable
                ? ""
                : " · Lecture seule"
            ),
            String(projet.idProjet)
          )
        );
      }

      const demande = new URLSearchParams(
        location.search
      ).get("projet");

      const selection = projets.find(
        projet =>
          String(projet.idProjet) === demande
      );

      if (demande && !selection) {
        throw new Error(
          "Le projet demandé est introuvable."
        );
      }

      const premier =
        selection ||
        projets.find(
          projet => projet.modifiable
        ) ||
        projets[0];

      selecteur.value =
        String(premier.idProjet);

      selecteur.disabled = false;

      await chargerTaches();

    } catch (erreur) {
      afficherErreur(
        erreurListe,
        erreur
      );

      messageTableau(
        "Impossible de charger les projets."
      );

      texte(
        "taskSummary",
        "Chargement impossible."
      );
    }
  }

  window.addEventListener(
    "pageshow",
    event => {
      if (
        event.persisted &&
        !sauvegarde
      ) {
        initialiser();
      }
    }
  );

  initialiser();
})();