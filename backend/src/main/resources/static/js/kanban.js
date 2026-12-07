(() => {
  "use strict";

  const $ = id => document.getElementById(id);
  const projet = $("kanbanProjet");

  if (!projet) return;

  const employe = $("kanbanEmploye");
  const recherche = $("kanbanRecherche");
  const actualiser = $("kanbanActualiser");
  const lienTaches = $("kanbanGererTaches");
  const erreur = $("kanbanErreur");
  const succes = $("kanbanSucces");
  const message = $("kanbanMessage");
  const board = $("kanbanBoard");

  const colonnes = {
    ACTIVE: [
      "Active",
      "tachesActives",
      "compteurActives"
    ],
    EN_ATTENTE: [
      "En attente",
      "tachesAttente",
      "compteurAttente"
    ],
    EN_REVISION: [
      "En révision",
      "tachesRevision",
      "compteurRevision"
    ],
    TERMINEE: [
      "Terminée",
      "tachesTerminees",
      "compteurTerminees"
    ]
  };

  let projets = [];
  let donnees = null;
  let chargement = false;
  let ecriture = false;
  let version = 0;
  let glissement = null;

  function element(tag, classe = "", contenu = "") {
    const resultat = document.createElement(tag);
    resultat.className = classe;
    resultat.textContent = String(contenu);
    return resultat;
  }

  function texte(id, contenu) {
    $(id).textContent = String(contenu);
  }

  function afficherErreur(faute) {
    erreur.textContent = faute.name === "AbortError"
      ? "Le serveur met trop de temps à répondre. Actualisez le Kanban avant de réessayer."
      : faute instanceof TypeError
        ? "Impossible de joindre le serveur. Actualisez le Kanban avant de réessayer."
        : faute.message || "Une erreur est survenue.";

    erreur.classList.remove("d-none");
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

  function pourcentage(valeur) {
    return valeur == null
      ? "N/A"
      : Number(valeur).toLocaleString(
          "fr-CA",
          { maximumFractionDigits: 1 }
        ) + " %";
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

  function controles() {
    const bloque = chargement || ecriture;

    projet.disabled =
      bloque || !projets.length;

    employe.disabled =
      bloque || !donnees || !donnees.taches.length;

    recherche.disabled =
      bloque || !donnees || !donnees.taches.length;

    actualiser.disabled =
      bloque || !projets.length;

    board.setAttribute(
      "aria-busy",
      String(bloque)
    );

    const disponible =
      !bloque && donnees != null;

    lienTaches.href = disponible
      ? "taches.html?projet=" +
        encodeURIComponent(donnees.projet.idProjet)
      : "#";

    lienTaches.classList.toggle(
      "disabled",
      !disponible
    );

    lienTaches.setAttribute(
      "aria-disabled",
      String(!disponible)
    );

    lienTaches.tabIndex =
      disponible ? 0 : -1;

    lienTaches.textContent =
      donnees?.projet.modifiable
        ? "Gérer les tâches"
        : "Voir les tâches";

    const index = new Map(
      (donnees?.taches ?? []).map(
        tache => [tache.idTache, tache]
      )
    );

    for (
      const carte of board.querySelectorAll(
        "article[data-carte]"
      )
    ) {
      const tache = index.get(
        Number(carte.dataset.carte)
      );

      const autorise =
        !bloque &&
        donnees?.projet.modifiable &&
        tache?.modifiable;

      carte.draggable = Boolean(autorise);

      carte.classList.toggle(
        "kanban-draggable",
        Boolean(autorise)
      );
    }

    for (
      const choix of board.querySelectorAll(
        "button[data-deplacer]"
      )
    ) {
      const tache = index.get(
        Number(choix.dataset.tache)
      );

      choix.disabled =
        bloque ||
        !donnees?.projet.modifiable ||
        !tache?.modifiable;
    }
  }

  function viderColonnes(
    contenu = "Aucune tâche.",
    compteur = "—"
  ) {
    for (
      const [, zone, nombre] of Object.values(colonnes)
    ) {
      $(zone).replaceChildren(
        element(
          "p",
          "text-center text-muted small py-4 mb-0",
          contenu
        )
      );

      texte(nombre, compteur);
    }
  }

  function verifier(resultat, idProjet) {
    if (
      !resultat ||
      resultat.projet?.idProjet !== idProjet ||
      typeof resultat.projet.modifiable !== "boolean" ||
      !Array.isArray(resultat.taches) ||
      !Number.isInteger(resultat.finales) ||
      resultat.finales < 0 ||
      !Number.isInteger(resultat.finalesTerminees) ||
      resultat.finalesTerminees < 0 ||
      resultat.finalesTerminees > resultat.finales ||
      resultat.heuresEstimees == null ||
      !Number.isFinite(Number(resultat.heuresEstimees)) ||
      Number(resultat.heuresEstimees) < 0 ||
      (
        resultat.finales > 0 &&
        (
          resultat.progression == null ||
          !Number.isFinite(Number(resultat.progression)) ||
          Number(resultat.progression) < 0 ||
          Number(resultat.progression) > 100
        )
      )
    ) {
      throw new Error(
        "Données du Kanban invalides."
      );
    }

    const ids = new Set();

    for (const tache of resultat.taches) {
      if (
        !Number.isInteger(tache.idTache) ||
        tache.idTache <= 0 ||
        ids.has(tache.idTache) ||
        !Object.hasOwn(colonnes, tache.statutTache) ||
        typeof tache.nomTache !== "string" ||
        typeof tache.modifiable !== "boolean" ||
        typeof tache.tacheFinale !== "boolean" ||
        !Array.isArray(tache.employes) ||
        !Number.isInteger(tache.finales) ||
        tache.finales < 1 ||
        !Number.isInteger(tache.finalesTerminees) ||
        tache.finalesTerminees < 0 ||
        tache.finalesTerminees > tache.finales ||
        tache.progression == null ||
        !Number.isFinite(Number(tache.progression)) ||
        Number(tache.progression) < 0 ||
        Number(tache.progression) > 100 ||
        tache.heuresEstimees == null ||
        !Number.isFinite(Number(tache.heuresEstimees)) ||
        Number(tache.heuresEstimees) < 0
      ) {
        throw new Error(
          "Une carte du Kanban est invalide."
        );
      }

      ids.add(tache.idTache);

      for (const personne of tache.employes) {
        if (
          !Number.isInteger(personne.idUtilisateur) ||
          personne.idUtilisateur <= 0 ||
          typeof personne.prenom !== "string" ||
          typeof personne.nom !== "string"
        ) {
          throw new Error(
            "Affectation invalide dans le Kanban."
          );
        }
      }
    }

    return resultat;
  }

  function remplirEmployes() {
    const ancien = employe.value;
    const personnes = new Map();

    for (const tache of donnees.taches) {
      for (const personne of tache.employes) {
        personnes.set(
          personne.idUtilisateur,
          personne
        );
      }
    }

    employe.replaceChildren(
      new Option("Tous les employés", ""),
      new Option(
        "Tâches non affectées",
        "sans-affectation"
      )
    );

    const tries = [...personnes.values()].sort(
      (a, b) =>
        (a.prenom + " " + a.nom).localeCompare(
          b.prenom + " " + b.nom,
          "fr"
        )
    );

    for (const personne of tries) {
      employe.add(
        new Option(
          personne.prenom + " " + personne.nom +
          (personne.estActif ? "" : " · Inactif"),
          String(personne.idUtilisateur)
        )
      );
    }

    if (
      ancien === "sans-affectation" ||
      [...personnes.keys()].some(
        id => String(id) === ancien
      )
    ) {
      employe.value = ancien;
    }
  }

  function barre(valeur, libelle) {
    const piste = element(
      "div",
      "progress mt-2"
    );

    piste.style.height = "6px";
    piste.setAttribute("role", "progressbar");
    piste.setAttribute("aria-label", libelle);
    piste.setAttribute("aria-valuemin", "0");
    piste.setAttribute("aria-valuemax", "100");

    piste.setAttribute(
      "aria-valuenow",
      String(valeur ?? 0)
    );

    const rempli = element(
      "div",
      "progress-bar"
    );

    rempli.style.width =
      String(valeur ?? 0) + "%";

    piste.appendChild(rempli);
    return piste;
  }

  function carte(tache) {
    const resultat = element(
      "article",
      "kanban-task-card p-3"
    );

    resultat.dataset.carte =
      String(tache.idTache);

    const entete = element(
      "div",
      "d-flex align-items-start justify-content-between gap-2"
    );

    const titre = element(
      "button",
      "kanban-task-title",
      tache.nomTache
    );

    titre.type = "button";
    titre.dataset.details =
      String(tache.idTache);
    titre.title = "Afficher les détails";

    const menu = element(
      "div",
      "dropdown flex-shrink-0"
    );

    const bouton = element(
      "button",
      "btn btn-sm btn-link text-muted p-0"
    );

    bouton.type = "button";
    bouton.dataset.bsToggle = "dropdown";
    bouton.setAttribute("aria-expanded", "false");

    bouton.setAttribute(
      "aria-label",
      "Actions pour " + tache.nomTache
    );

    const icone = element(
      "i",
      "bi bi-three-dots"
    );

    icone.setAttribute("aria-hidden", "true");
    bouton.appendChild(icone);

    const liste = element(
      "ul",
      "dropdown-menu dropdown-menu-end"
    );

    const ligneDetails = element("li");

    const details = element(
      "button",
      "dropdown-item",
      "Voir les détails"
    );

    details.type = "button";
    details.dataset.details =
      String(tache.idTache);

    ligneDetails.appendChild(details);
    liste.appendChild(ligneDetails);

    if (
      donnees.projet.modifiable &&
      tache.modifiable
    ) {
      const separation = element("li");

      separation.appendChild(
        element("hr", "dropdown-divider")
      );

      liste.appendChild(separation);

      const libelle = element("li");

      libelle.appendChild(
        element(
          "h6",
          "dropdown-header",
          "Déplacer vers"
        )
      );

      liste.appendChild(libelle);

      for (
        const [code, [nom]] of Object.entries(colonnes)
      ) {
        if (code === tache.statutTache) continue;

        const ligne = element("li");

        const action = element(
          "button",
          "dropdown-item",
          nom
        );

        action.type = "button";
        action.dataset.deplacer = code;
        action.dataset.tache =
          String(tache.idTache);

        ligne.appendChild(action);
        liste.appendChild(ligne);
      }
    }

    menu.append(bouton, liste);
    entete.append(titre, menu);
    resultat.appendChild(entete);

    if (!tache.tacheFinale) {
      const attente =
        tache.finalesTerminees === tache.finales &&
        tache.statutTache !== "TERMINEE";

      const resume = element(
        "small",
        "d-block mt-2 " +
        (
          attente
            ? "text-warning-emphasis"
            : "text-muted"
        ),
        "Branche · " +
        pourcentage(tache.progression)
      );

      resume.title = attente
        ? "Toutes les tâches finales sont terminées. La fermeture du parent reste à confirmer."
        : tache.finalesTerminees + " / " +
          tache.finales + " tâches finales terminées";

      resultat.append(
        resume,
        barre(
          tache.progression,
          "Progression de " + tache.nomTache
        )
      );
    }

    return resultat;
  }

  function creerFenetreDetails() {
    if ($("kanbanDetailModal")) return;

    const fenetre = element(
      "div",
      "modal fade"
    );

    fenetre.id = "kanbanDetailModal";
    fenetre.tabIndex = -1;

    fenetre.setAttribute(
      "aria-labelledby",
      "kanbanDetailTitre"
    );

    fenetre.setAttribute(
      "aria-hidden",
      "true"
    );

    // Structure fixe. Les informations sont ajoutées avec textContent.
    fenetre.innerHTML = `
      <div class="modal-dialog modal-dialog-centered modal-dialog-scrollable modal-lg">
        <div class="modal-content">
          <div class="modal-header">
            <h2 class="modal-title" id="kanbanDetailTitre">
              Détail de la tâche
            </h2>
            <button type="button"
                    class="btn-close"
                    data-bs-dismiss="modal"
                    aria-label="Fermer"></button>
          </div>

          <div class="modal-body"
               id="kanbanDetailContenu"></div>

          <div class="modal-footer">
            <a class="btn btn-outline-lag"
               id="kanbanDetailHierarchie">
              Voir la hiérarchie
            </a>
            <button type="button"
                    class="btn btn-primary"
                    data-bs-dismiss="modal">
              Fermer
            </button>
          </div>
        </div>
      </div>
    `;

    document.body.appendChild(fenetre);
  }

  function afficherDetails(idTache) {
    const tache = donnees?.taches.find(
      item => item.idTache === idTache
    );

    if (!tache) return;

    if (!window.bootstrap) {
      afficherErreur(
        new Error("Bootstrap n'est pas chargé.")
      );
      return;
    }

    creerFenetreDetails();

    const parent = donnees.taches.find(
      item =>
        item.idTache === tache.idTacheParente
    );

    const personnes = tache.employes.map(
      personne =>
        personne.prenom + " " + personne.nom +
        (personne.estActif ? "" : " (inactif)")
    );

    texte(
      "kanbanDetailTitre",
      tache.nomTache
    );

    const liste = element(
      "dl",
      "row mb-0"
    );

    const champs = [
      [
        "Projet",
        donnees.projet.codeProjet + " — " +
        donnees.projet.titre
      ],
      [
        "Statut",
        colonnes[tache.statutTache][0]
      ],
      [
        "Type",
        tache.tacheFinale
          ? "Tâche finale"
          : "Tâche parente"
      ],
      [
        "Tâche parente",
        parent?.nomTache ?? "Aucune"
      ],
      [
        "Estimation",
        heures(tache.heuresEstimees) +
        (tache.tacheFinale ? "" : " · Calculée")
      ],
      [
        "Échéance",
        dateFormatee(tache.dateEcheance) +
        (tache.enRetard ? " · En retard" : "")
      ],
      [
        "Employés affectés",
        personnes.length
          ? personnes.join(", ")
          : "Aucun"
      ],
      [
        "Progression",
        pourcentage(tache.progression)
      ],
      [
        "Tâches finales terminées",
        tache.finalesTerminees + " / " +
        tache.finales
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

      contenu.style.whiteSpace = "pre-wrap";
      contenu.style.overflowWrap = "anywhere";

      liste.append(
        element(
          "dt",
          "col-sm-4",
          libelle
        ),
        contenu
      );
    }

    $("kanbanDetailContenu").replaceChildren(
      liste
    );

    window.CommentairesTache.afficher($("kanbanDetailContenu"), idTache);

    $("kanbanDetailHierarchie").href =
      "taches.html?projet=" +
      encodeURIComponent(donnees.projet.idProjet);

    bootstrap.Modal.getOrCreateInstance(
      $("kanbanDetailModal")
    ).show();
  }

  function terminerGlissement() {
    glissement = null;

    board.classList.remove(
      "kanban-en-deplacement"
    );

    for (
      const carte of board.querySelectorAll(
        "article[data-carte]"
      )
    ) {
      carte.classList.remove(
        "kanban-dragging"
      );
    }

    for (
      const zone of board.querySelectorAll(
        "[data-kanban-statut]"
      )
    ) {
      zone.classList.remove(
        "kanban-drop-target"
      );
    }
  }

  function zoneDepot(cible) {
    const zone = cible.closest(
      "[data-kanban-statut]"
    );

    return zone && board.contains(zone)
      ? zone
      : null;
  }

  function afficher() {
    if (!donnees) return;

    const terme = normaliser(
      recherche.value.trim()
    );

    const visibles = donnees.taches.filter(
      tache => {
        const affectation =
          employe.value === "sans-affectation"
            ? tache.employes.length === 0
            : !employe.value ||
              tache.employes.some(
                personne =>
                  String(personne.idUtilisateur) ===
                  employe.value
              );

        return affectation &&
          normaliser(
            tache.nomTache + " " +
            (tache.description ?? "")
          ).includes(terme);
      }
    );

    texte(
      "kanbanProjetTitre",
      donnees.projet.codeProjet + " — " +
      donnees.projet.titre
    );

    texte(
      "nombreTaches",
      visibles.length + " affichée(s) sur " +
      donnees.taches.length + " tâche(s)"
    );

    texte(
      "kanbanTotalFinales",
      donnees.finales
    );

    texte(
      "kanbanTermineesFinales",
      donnees.finalesTerminees
    );

    texte(
      "kanbanProgression",
      pourcentage(donnees.progression)
    );

    texte(
      "kanbanHeures",
      heures(donnees.heuresEstimees)
    );

    // Heures réelles du projet sous l'estimation (L1.6).
    window.LagSuivi?.totalProjet(
      $("kanbanHeures").parentElement,
      donnees.projet.idProjet
    );

    $("kanbanProgressBar").replaceChildren(
      barre(
        donnees.progression,
        "Progression du projet"
      )
    );

    message.className =
      "alert " +
      (
        donnees.projet.modifiable
          ? "alert-info"
          : "alert-warning"
      );

    message.textContent =
      !donnees.taches.length
        ? "Ce projet ne contient aucune tâche pour le moment."
        : !donnees.projet.modifiable
          ? "Projet d'un autre gestionnaire : consultation en lecture seule."
          : !visibles.length
            ? "Aucune tâche ne correspond aux filtres sélectionnés."
            : "Maintenez le clic sur une carte pour la déplacer. Cliquez sur son titre pour les détails.";

    for (
      const [code, [, zone, nombre]] of
      Object.entries(colonnes)
    ) {
      const cartes = visibles.filter(
        tache => tache.statutTache === code
      );

      texte(
        nombre,
        cartes.length
      );

      if (!cartes.length) {
        $(zone).replaceChildren(
          element(
            "p",
            "text-center text-muted small py-4 mb-0",
            "Aucune tâche à afficher."
          )
        );

      } else {
        const fragment =
          document.createDocumentFragment();

        for (const tache of cartes) {
          fragment.appendChild(
            carte(tache)
          );
        }

        $(zone).replaceChildren(fragment);
      }
    }

    controles();
  }

  function installer(resultat, idProjet) {
    donnees = verifier(
      resultat,
      idProjet
    );

    remplirEmployes();
    afficher();
  }

  async function chargerTableau() {
    window.LagSuivi?.oublier();
    if (ecriture) return;

    const numero = ++version;
    const idProjet = Number(projet.value);

    terminerGlissement();

    donnees = null;
    chargement = true;

    erreur.classList.add("d-none");
    succes.classList.add("d-none");

    viderColonnes("Chargement…");

    for (const id of [
      "kanbanTotalFinales",
      "kanbanTermineesFinales",
      "kanbanProgression",
      "kanbanHeures",
      "nombreTaches"
    ]) {
      texte(id, "—");
    }

    $("kanbanProgressBar").replaceChildren();

    message.className = "alert alert-info";
    message.textContent = "Chargement du Kanban…";

    controles();

    try {
      if (
        !Number.isInteger(idProjet) ||
        idProjet <= 0
      ) {
        throw new Error(
          "Choisissez un projet."
        );
      }

      const resultat = await demanderJson(
        "/api/projets/" + idProjet + "/kanban"
      );

      if (numero !== version) return;

      installer(
        resultat,
        idProjet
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

    } catch (faute) {
      if (numero !== version) return;

      donnees = null;
      afficherErreur(faute);

      viderColonnes(
        "Kanban indisponible."
      );

      texte(
        "kanbanProjetTitre",
        "Kanban indisponible"
      );

      message.className =
        "alert alert-info d-none";

    } finally {
      if (numero === version) {
        chargement = false;
        controles();
      }
    }
  }

  async function changerStatut(
    idTache,
    nouveauStatut,
    choix
  ) {
    const tache = donnees?.taches.find(
      item => item.idTache === idTache
    );

    if (
      ecriture ||
      chargement ||
      !donnees?.projet.modifiable ||
      !tache?.modifiable
    ) {
      return;
    }

    if (
      nouveauStatut === tache.statutTache
    ) {
      return;
    }

    erreur.classList.add("d-none");
    succes.classList.add("d-none");

    if (
      !Object.hasOwn(colonnes, nouveauStatut)
    ) {
      if (choix) {
        choix.value = tache.statutTache;
      }

      afficherErreur(
        new Error("Statut invalide.")
      );

      return;
    }

    let confirmerFermeture = false;

    if (
      !tache.tacheFinale &&
      nouveauStatut === "TERMINEE"
    ) {
      if (
        tache.finalesTerminees !== tache.finales
      ) {
        if (choix) {
          choix.value = tache.statutTache;
        }

        afficherErreur(
          new Error(
            "Terminez toutes les tâches finales de la branche avant de fermer le parent."
          )
        );

        return;
      }

      confirmerFermeture = window.confirm(
        "Toutes les tâches finales de cette branche sont terminées.\n\n" +
        "Confirmer la fermeture de « " +
        tache.nomTache + " » ?"
      );

      if (!confirmerFermeture) {
        if (choix) {
          choix.value = tache.statutTache;
        }

        return;
      }
    }

    const idProjet =
      donnees.projet.idProjet;

    ecriture = true;
    controles();

    try {
      const csrf = await demanderJson(
        "/api/csrf"
      );

      if (
        !csrf.headerName ||
        !csrf.token
      ) {
        throw new Error(
          "Session expirée. Reconnectez-vous."
        );
      }

      const resultat = await demanderJson(
        "/api/projets/" + idProjet +
        "/kanban/taches/" + idTache +
        "/statut",
        {
          method: "PATCH",

          headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token
          },

          body: JSON.stringify({
            statutTache: nouveauStatut,
            statutAttendu: tache.statutTache,
            confirmerFermeture
          })
        }
      );

      installer(
        resultat,
        idProjet
      );

      succes.textContent =
        "Statut de « " + tache.nomTache +
        " » enregistré.";

      succes.classList.remove("d-none");

    } catch (faute) {
      if (choix) {
        choix.value = tache.statutTache;
      }

      afficherErreur(faute);

    } finally {
      ecriture = false;
      controles();
    }
  }

  async function initialiser() {
    if (ecriture) return;

    const numero = ++version;

    terminerGlissement();

    if (
      $("kanbanDetailModal") &&
      window.bootstrap
    ) {
      bootstrap.Modal.getInstance(
        $("kanbanDetailModal")
      )?.hide();

      $("kanbanDetailContenu").replaceChildren();
    }

    chargement = true;
    donnees = null;
    projets = [];

    erreur.classList.add("d-none");
    succes.classList.add("d-none");

    viderColonnes("Chargement…");
    controles();

    try {
      const resultat = await demanderJson(
        "/api/projets"
      );

      if (numero !== version) return;

      if (!Array.isArray(resultat)) {
        throw new Error(
          "Liste des projets invalide."
        );
      }

      projets = resultat;
      projet.replaceChildren();

      if (!projets.length) {
        projet.add(
          new Option(
            "Aucun projet disponible",
            ""
          )
        );

        employe.replaceChildren(
          new Option(
            "Tous les employés",
            ""
          )
        );

        viderColonnes(
          "Aucune tâche.",
          "0"
        );

        texte(
          "kanbanProjetTitre",
          "Aucun projet sélectionné"
        );

        texte("nombreTaches", "0 tâche");
        texte("kanbanTotalFinales", 0);
        texte("kanbanTermineesFinales", 0);
        texte("kanbanProgression", "N/A");
        texte("kanbanHeures", "0 h");

        $("kanbanProgressBar").replaceChildren();

        message.className = "alert alert-info";

        message.textContent =
          "Aucun projet disponible. Créez un projet depuis la page Projets.";

        return;
      }

      for (const item of projets) {
        projet.add(
          new Option(
            item.codeProjet + " — " + item.titre +
            (item.modifiable ? "" : " · Lecture seule"),
            String(item.idProjet)
          )
        );
      }

      const demande = new URLSearchParams(
        location.search
      ).get("projet");

      const selection = projets.find(
        item =>
          String(item.idProjet) === demande
      );

      if (demande && !selection) {
        throw new Error(
          "Le projet demandé est introuvable."
        );
      }

      projet.value = String(
        (
          selection ||
          projets.find(item => item.modifiable) ||
          projets[0]
        ).idProjet
      );

      await chargerTableau();

    } catch (faute) {
      if (numero !== version) return;

      afficherErreur(faute);

      viderColonnes(
        "Chargement impossible."
      );

      message.className =
        "alert alert-info d-none";

    } finally {
      if (numero === version) {
        chargement = false;
        controles();
      }
    }
  }

  projet.addEventListener(
    "change",
    () => {
      employe.value = "";
      recherche.value = "";
      chargerTableau();
    }
  );

  employe.addEventListener(
    "change",
    afficher
  );

  recherche.addEventListener(
    "input",
    afficher
  );

  actualiser.addEventListener(
    "click",
    chargerTableau
  );

  lienTaches.addEventListener(
    "click",
    event => {
      if (
        !donnees ||
        chargement ||
        ecriture
      ) {
        event.preventDefault();
      }
    }
  );

  board.addEventListener(
    "click",
    event => {
      const action = event.target.closest(
        "button[data-deplacer]"
      );

      if (action) {
        event.preventDefault();

        changerStatut(
          Number(action.dataset.tache),
          action.dataset.deplacer,
          null
        );

        return;
      }

      const details = event.target.closest(
        "button[data-details]"
      );

      if (details) {
        afficherDetails(
          Number(details.dataset.details)
        );
      }
    }
  );

  board.addEventListener(
    "dragstart",
    event => {
      const carte = event.target.closest(
        "article[data-carte]"
      );

      const tache = donnees?.taches.find(
        item =>
          String(item.idTache) ===
          carte?.dataset.carte
      );

      if (
        !carte ||
        event.target.closest(".dropdown") ||
        chargement ||
        ecriture ||
        !donnees?.projet.modifiable ||
        !tache?.modifiable ||
        !event.dataTransfer
      ) {
        event.preventDefault();
        return;
      }

      glissement = {
        idTache: tache.idTache,
        idProjet: donnees.projet.idProjet,
        statut: tache.statutTache
      };

      event.dataTransfer.effectAllowed = "move";

      event.dataTransfer.setData(
        "text/plain",
        String(tache.idTache)
      );

      carte.classList.add(
        "kanban-dragging"
      );

      board.classList.add(
        "kanban-en-deplacement"
      );
    }
  );

  board.addEventListener(
    "dragover",
    event => {
      const zone = zoneDepot(
        event.target
      );

      if (
        !zone ||
        !glissement ||
        chargement ||
        ecriture ||
        glissement.idProjet !==
          donnees?.projet.idProjet
      ) {
        return;
      }

      event.preventDefault();

      const possible =
        zone.dataset.kanbanStatut !==
        glissement.statut;

      if (event.dataTransfer) {
        event.dataTransfer.dropEffect =
          possible ? "move" : "none";
      }

      for (
        const colonne of board.querySelectorAll(
          "[data-kanban-statut]"
        )
      ) {
        colonne.classList.toggle(
          "kanban-drop-target",
          colonne === zone && possible
        );
      }
    }
  );

  board.addEventListener(
    "dragleave",
    event => {
      const zone = zoneDepot(
        event.target
      );

      if (
        zone &&
        (
          !event.relatedTarget ||
          !zone.contains(event.relatedTarget)
        )
      ) {
        zone.classList.remove(
          "kanban-drop-target"
        );
      }
    }
  );

  board.addEventListener(
    "drop",
    event => {
      const zone = zoneDepot(
        event.target
      );

      if (
        !zone ||
        !glissement ||
        chargement ||
        ecriture
      ) {
        return;
      }

      event.preventDefault();

      const mouvement = glissement;
      const statut =
        zone.dataset.kanbanStatut;

      terminerGlissement();

      if (
        mouvement.idProjet ===
        donnees?.projet.idProjet
      ) {
        changerStatut(
          mouvement.idTache,
          statut,
          null
        );
      }
    }
  );

  board.addEventListener(
    "dragend",
    terminerGlissement
  );

  for (
    const [code, [, zone]] of
    Object.entries(colonnes)
  ) {
    $(zone).closest(
      ".kanban-column"
    ).dataset.kanbanStatut = code;
  }

  window.addEventListener(
    "pageshow",
    event => {
      if (
        event.persisted &&
        !ecriture
      ) {
        initialiser();
      }
    }
  );

  initialiser();
})();