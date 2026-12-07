(() => {
  "use strict";

  // Heures réelles sous le budget des projets (L1.6).
  const avecSuivi = (cellule, idProjet) =>
    window.LagSuivi ? window.LagSuivi.avecProjet(cellule, idProjet) : cellule;

  const $ = id => document.getElementById(id);

  if (!$("projectsBody")) return;

  const statuts = {
    ACTIF: "Actif",
    EN_ATTENTE: "En attente",
    COMPLETE: "Complété"
  };

  const nombre = new Intl.NumberFormat("fr-CA", {
    maximumFractionDigits: 2
  });

  const modal = bootstrap.Modal.getOrCreateInstance(
    $("projectModal")
  );

  const progression = new Map();
  const cellules = new Map();

  let projets = [];
  let gestionnaires = [];
  let edition = null;

  let chargement = false;
  let ouverture = false;
  let sauvegarde = false;
  let version = 0;

  const actif = valeur =>
    [true, 1, "true", "1"].includes(valeur);

  const nom = projet =>
    [projet.prenomGestionnaire, projet.nomGestionnaire]
      .filter(Boolean)
      .join(" ");

  const normaliser = valeur =>
    String(valeur ?? "")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLowerCase();

  function element(balise, texte, classe = "") {
    const e = document.createElement(balise);

    e.textContent = texte ?? "";
    e.className = classe;

    return e;
  }

  function message(id, texte = "") {
    $(id).textContent = texte;
    $(id).classList.toggle("d-none", !texte);
  }

  function controles() {
    const bloque = chargement || ouverture || sauvegarde;

    $("refreshProjects").disabled = bloque;
    $("newProject").disabled =
      bloque || !gestionnaires.length;

    $("projectsBody")
      .querySelectorAll("button")
      .forEach(bouton => {
        bouton.disabled = bloque;
      });
  }

  async function api(url, options = {}) {
    const abort = new AbortController();

    const delai = setTimeout(
      () => abort.abort(),
      15000
    );

    try {
      const reponse = await fetch(url, {
        credentials: "same-origin",
        cache: "no-store",
        ...options,
        signal: abort.signal,
        headers: {
          Accept: "application/json",
          ...options.headers
        }
      });

      if (reponse.redirected || reponse.status === 401) {
        throw new Error(
          "Session expirée. Reconnectez-vous."
        );
      }

      const json = await reponse.json().catch(() => null);

      if (!reponse.ok) {
        const raison =
          reponse.status === 403
            ? "Accès refusé. Vérifiez votre session administrateur."
            : reponse.status === 404
              ? "Adresse API ou projet introuvable (HTTP 404)."
              : `Opération refusée par le serveur (HTTP ${reponse.status}).`;

        throw new Error(json?.message || raison);
      }

      if (json === null) {
        throw new Error("Réponse de l'API invalide.");
      }

      return json;

    } catch (erreur) {
      if (erreur.name === "AbortError") {
        throw new Error(
          "Le serveur met trop de temps à répondre."
        );
      }

      if (erreur instanceof TypeError) {
        throw new Error(
          "Impossible de joindre le serveur."
        );
      }

      throw erreur;

    } finally {
      clearTimeout(delai);
    }
  }

  function afficherProgression(id, cellule) {
    const resultat = progression.get(id);

    cellule.textContent = !resultat
      ? "…"
      : resultat.erreur
        ? "—"
        : resultat.finales === 0
          ? "N/A"
          : `${nombre.format(resultat.valeur)} %`;

    cellule.title =
      resultat?.erreur ||
      (
        resultat?.finales === 0
          ? "Aucune tâche finale."
          : "Progression des tâches finales."
      );
  }

  function afficher() {
    const recherche = normaliser(
      $("projectSearch").value.trim()
    );

    const liste = projets.filter(projet =>
      (
        !$("managerFilter").value ||
        String(projet.idGestionnaire) ===
          $("managerFilter").value
      ) &&
      (
        !$("statusFilter").value ||
        projet.statutProjet === $("statusFilter").value
      ) &&
      normaliser([
        projet.codeProjet,
        projet.titre,
        projet.description,
        nom(projet)
      ].join(" ")).includes(recherche)
    );

    $("projectsBody").replaceChildren();
    cellules.clear();

    for (const projet of liste) {
      const ligne = element("tr");
      const titre = element("td");

      titre.append(
        element(
          "small",
          projet.codeProjet,
          "text-primary d-block"
        ),
        element("strong", projet.titre)
      );

      const celluleProgression = element("td");

      cellules.set(
        projet.idProjet,
        celluleProgression
      );

      afficherProgression(
        projet.idProjet,
        celluleProgression
      );

      const actions = element("td");

      const groupe = element(
        "div",
        "",
        "d-flex flex-wrap gap-2"
      );

      if (projet.modifiable === true) {
        const bouton = element(
          "button",
          "Modifier",
          "btn btn-sm btn-outline-lag"
        );

        bouton.type = "button";

        bouton.addEventListener(
          "click",
          () => ouvrir(projet.idProjet)
        );

        groupe.append(bouton);
        const supprimer = element("button", "Supprimer", "btn btn-sm btn-outline-danger");
        supprimer.type = "button";
        supprimer.addEventListener("click", () => {
          if (chargement || ouverture || sauvegarde) return;
          window.LagSuppressionProjet.ouvrir(projet.idProjet, id => {
            projets = projets.filter(p => p.idProjet !== id);
            progression.delete(id); cellules.delete(id); afficher();
            message("projectSuccess", "Projet supprimé. Les autres projets et les modèles sont conservés.");
          });
        });
        groupe.append(supprimer);
      }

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
        element("td", nom(projet) || "—"),
        element(
          "td",
          statuts[projet.statutProjet] ||
            projet.statutProjet
        ),
        element("td", projet.dateDebut || "—"),
        element("td", projet.dateEcheance || "—"),
        avecSuivi(element(
          "td",
          projet.heuresEstimeesTotales == null
            ? "—"
            : `${nombre.format(
                projet.heuresEstimeesTotales
              )} h`
        ), projet.idProjet),
        celluleProgression,
        actions
      );

      $("projectsBody").append(ligne);
    }

    if (!liste.length) {
      const ligne = element("tr");

      const cellule = element(
        "td",
        projets.length
          ? "Aucun projet ne correspond aux filtres."
          : "Aucun projet enregistré.",
        "text-center py-4"
      );

      cellule.colSpan = 8;
      ligne.append(cellule);

      $("projectsBody").append(ligne);
    }

    $("projectsCount").textContent =
      `${liste.length} affiché(s) sur ` +
      `${projets.length} projet(s).`;

    controles();
  }

  async function chargerProgressions(generation, liste) {
    const file = [...liste];

    async function travail() {
      while (file.length && generation === version) {
        const projet = file.shift();

        let resultat;

        try {
          const tableau = await api(
            `/api/projets/${projet.idProjet}/kanban`
          );

          const finales = Number(tableau.finales);

          const terminees = Number(
            tableau.finalesTerminees
          );

          if (
            !Number.isInteger(finales) ||
            finales < 0 ||
            !Number.isInteger(terminees) ||
            terminees < 0 ||
            terminees > finales
          ) {
            throw new Error(
              "Progression indisponible."
            );
          }

          resultat = {
            finales,
            valeur: finales
              ? terminees * 100 / finales
              : null
          };

        } catch (erreur) {
          resultat = {
            erreur: erreur.message
          };
        }

        if (generation !== version) return;

        progression.set(
          projet.idProjet,
          resultat
        );

        if (cellules.has(projet.idProjet)) {
          afficherProgression(
            projet.idProjet,
            cellules.get(projet.idProjet)
          );
        }
      }
    }

    await Promise.all([
      travail(),
      travail(),
      travail()
    ]);
  }

  async function charger() {
    window.LagSuivi?.oublier();
    if (chargement || ouverture || sauvegarde) return;

    chargement = true;
    controles();
    message("adminError");

    const generation = ++version;

    progression.clear();

    const [liste, comptes] =
      await Promise.allSettled([
        api("/api/projets"),
        api("/api/utilisateurs")
      ]);

    const erreurs = [];

    projets = [];
    gestionnaires = [];

    if (
      liste.status === "fulfilled" &&
      Array.isArray(liste.value)
    ) {
      projets = liste.value;
    } else {
      erreurs.push(
        liste.reason?.message ||
        "Liste des projets invalide."
      );
    }

    if (
      comptes.status === "fulfilled" &&
      Array.isArray(comptes.value)
    ) {
      gestionnaires = comptes.value.filter(
        utilisateur =>
          utilisateur.codeRole === "GESTIONNAIRE" &&
          actif(utilisateur.estActif)
      );

      document
        .querySelectorAll("[data-total-users]")
        .forEach(e => {
          e.textContent = comptes.value.length;
        });

      if (!gestionnaires.length) {
        erreurs.push(
          "Création indisponible : aucun gestionnaire actif."
        );
      }
    } else {
      erreurs.push(
        comptes.reason?.message ||
        "Liste des gestionnaires indisponible."
      );
    }

    const selection = $("managerFilter").value;

    $("managerFilter").replaceChildren(
      new Option("Tous les gestionnaires", "")
    );

    const responsables = new Map(
      projets.map(projet => [
        String(projet.idGestionnaire),
        nom(projet)
      ])
    );

    for (const [id, libelle] of responsables) {
      $("managerFilter").append(
        new Option(libelle || id, id)
      );
    }

    $("managerFilter").value =
      responsables.has(selection)
        ? selection
        : "";

    chargement = false;

    afficher();
    message("adminError", erreurs.join(" "));

    if (
      liste.status !== "fulfilled" ||
      !Array.isArray(liste.value)
    ) {
      $("projectsBody")
        .firstElementChild
        .firstElementChild
        .textContent =
          "Liste des projets indisponible.";

      $("projectsCount").textContent =
        "Chargement impossible.";
    }

    void chargerProgressions(
      generation,
      projets
    );
  }

  function verifierDates() {
    const debut = $("pStart").value;
    const fin = $("pEnd").value;

    $("pEnd").setCustomValidity(
      debut && fin && fin <= debut
        ? "La date de fin doit être après la date de début."
        : ""
    );

    $("pEnd").min = "";

    if (/^\d{4}-\d{2}-\d{2}$/.test(debut)) {
      const date = new Date(
        `${debut}T00:00:00Z`
      );

      date.setUTCDate(
        date.getUTCDate() + 1
      );

      if (date.getUTCFullYear() <= 9999) {
        $("pEnd").min =
          date.toISOString().slice(0, 10);
      }
    }
  }

  async function ouvrir(id = null) {
    if (chargement || ouverture || sauvegarde) return;

    ouverture = true;
    controles();
    message("adminError");

    try {
      edition = id === null
        ? null
        : await api(`/api/projets/${id}`);

      if (
        edition &&
        edition.modifiable !== true
      ) {
        throw new Error(
          "Modification non autorisée."
        );
      }

      if (
        !edition &&
        !gestionnaires.length
      ) {
        throw new Error(
          "Aucun gestionnaire actif disponible."
        );
      }

      $("projectForm").reset();
      message("projectFormError");

      $("projectModalTitle").textContent =
        edition
          ? "Modifier le projet"
          : "Nouveau projet";

      $("saveProject").textContent =
        edition
          ? "Enregistrer les modifications"
          : "Créer le projet";

      $("pCode").value =
        edition?.codeProjet || "";

      $("pTitle").value =
        edition?.titre || "";

      $("pHours").value =
        edition?.heuresEstimeesTotales ?? 0;

      $("pStatus").value =
        edition?.statutProjet || "ACTIF";

      $("pStart").value =
        edition?.dateDebut || "";

      $("pEnd").value =
        edition?.dateEcheance || "";

      $("pDescription").value =
        edition?.description || "";

      $("pManager").replaceChildren();

      if (edition) {
        $("pManager").append(
          new Option(
            nom(edition) || "Responsable enregistré",
            edition.idGestionnaire
          )
        );
      } else {
        $("pManager").append(
          new Option(
            "Choisir un gestionnaire",
            ""
          )
        );

        gestionnaires.forEach(utilisateur => {
          $("pManager").append(
            new Option(
              `${utilisateur.prenom} ${utilisateur.nom}`,
              utilisateur.idUtilisateur
            )
          );
        });
      }

      $("pManager").disabled = !!edition;

      verifierDates();
      modal.show();

    } catch (erreur) {
      message("adminError", erreur.message);

    } finally {
      ouverture = false;
      controles();
    }
  }

  $("projectForm").addEventListener(
    "submit",
    async evenement => {
      evenement.preventDefault();

      if (
        sauvegarde ||
        ouverture ||
        chargement
      ) return;

      message("projectFormError");

      $("pTitle").value =
        $("pTitle").value.trim();

      verifierDates();

      if (
        !$("projectForm").reportValidity()
      ) return;

      const donnees = {
        codeProjet:
          edition?.codeProjet ?? null,

        titre:
          $("pTitle").value,

        description:
          $("pDescription").value.trim(),

        heuresEstimeesTotales:
          Number($("pHours").value),

        dateDebut:
          $("pStart").value,

        dateEcheance:
          $("pEnd").value,

        statutProjet:
          $("pStatus").value,

        idGestionnaire:
          edition
            ? null
            : Number($("pManager").value)
      };

      sauvegarde = true;
      controles();

      $("projectForm")
        .querySelectorAll(
          "input,select,textarea,button"
        )
        .forEach(champ => {
          champ.disabled = true;
        });

      $("saveProject").textContent =
        "Enregistrement…";

      let reussi = false;

      try {
        const csrf = await api("/api/csrf");

        if (
          !csrf.headerName ||
          !csrf.token
        ) {
          throw new Error(
            "Jeton de sécurité indisponible. Rechargez la page."
          );
        }

        await api(
          edition
            ? `/api/projets/${edition.idProjet}`
            : "/api/projets",
          {
            method: edition ? "PUT" : "POST",

            headers: {
              "Content-Type": "application/json",
              [csrf.headerName]: csrf.token
            },

            body: JSON.stringify(donnees)
          }
        );

        reussi = true;

        message(
          "projectSuccess",
          edition
            ? "Projet mis à jour."
            : "Projet créé."
        );

      } catch (erreur) {
        message(
          "projectFormError",
          erreur.message
        );

      } finally {
        sauvegarde = false;

        $("projectForm")
          .querySelectorAll(
            "input,select,textarea,button"
          )
          .forEach(champ => {
            champ.disabled = false;
          });

        $("pManager").disabled =
          !!edition;

        $("saveProject").textContent =
          edition
            ? "Enregistrer les modifications"
            : "Créer le projet";

        controles();
      }

      if (reussi) {
        modal.hide();
        await charger();
      }
    }
  );

  $("projectModal").addEventListener(
    "hide.bs.modal",
    evenement => {
      if (sauvegarde) {
        evenement.preventDefault();
      }
    }
  );

  $("projectModal").addEventListener(
    "shown.bs.modal",
    () => $("pTitle").focus()
  );

  $("pStart").addEventListener(
    "input",
    verifierDates
  );

  $("pEnd").addEventListener(
    "input",
    verifierDates
  );

  $("projectSearch").addEventListener(
    "input",
    afficher
  );

  $("managerFilter").addEventListener(
    "change",
    afficher
  );

  $("statusFilter").addEventListener(
    "change",
    afficher
  );

  $("refreshProjects").addEventListener(
    "click",
    charger
  );

  $("newProject").addEventListener(
    "click",
    () => ouvrir()
  );

  void charger();
})();