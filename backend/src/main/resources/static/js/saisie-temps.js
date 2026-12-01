(() => {
  "use strict";

  // Saisie des heures de l'employé (L1.2).
  // Le serveur revérifie toutes les règles : ce script ne fait qu'aider la saisie.

  const $ = id => document.getElementById(id);
  const formulaire = $("saisieForm");

  if (!formulaire) return;

  const champs = $("saisieChamps");
  const choixTache = $("task");
  const champDate = $("date");
  const champDuree = $("duration");
  const champNote = $("note");
  const annuler = $("saisieAnnuler");
  const enregistrer = $("saisieEnregistrer");
  const erreur = $("saisieErreur");
  const succes = $("saisieSucces");
  const tableau = $("saisiesBody");

  const statutsFeuille = {
    BROUILLON: ["Brouillon", "badge-brouillon"],
    SOUMISE: ["Soumise", "badge-soumise"],
    REJETEE: ["Rejetée", "badge-rejetee"],
    APPROUVEE: ["Approuvée", "badge-approuvee"]
  };

  let taches = [];
  let saisies = [];
  let idEnModification = null;
  let ecriture = false;

  // ---------------------------------------------------------------
  // Outils
  // ---------------------------------------------------------------

  function element(tag, classe = "", contenu = "") {
    const resultat = document.createElement(tag);
    resultat.className = classe;
    resultat.textContent = String(contenu);
    return resultat;
  }

  function aujourdHui() {
    // Date locale (America/Toronto sur le poste), au format AAAA-MM-JJ.
    const maintenant = new Date();
    maintenant.setMinutes(
      maintenant.getMinutes() - maintenant.getTimezoneOffset()
    );
    return maintenant.toISOString().slice(0, 10);
  }

  function dateFormatee(valeur) {
    const date = new Date(valeur + "T00:00:00");
    return Number.isNaN(date.getTime())
      ? "—"
      : date.toLocaleDateString("fr-CA");
  }

  function heures(valeur) {
    return Number(valeur).toLocaleString(
      "fr-CA",
      { maximumFractionDigits: 2 }
    ) + " h";
  }

  function montrer(zone, message) {
    zone.textContent = message;
    zone.classList.remove("d-none");
  }

  function cacherMessages() {
    erreur.classList.add("d-none");
    succes.classList.add("d-none");
  }

  function messageErreur(faute) {
    return faute.name === "AbortError"
      ? "Le serveur met trop de temps à répondre. Réessayez."
      : faute instanceof TypeError
        ? "Impossible de joindre le serveur."
        : faute.message || "Une erreur est survenue.";
  }

  async function demanderJson(url, options = {}) {
    const controleur = new AbortController();
    const delai = setTimeout(() => controleur.abort(), 15000);

    try {
      const reponse = await fetch(url, {
        credentials: "same-origin",
        cache: "no-store",
        ...options,
        headers: {
          Accept: "application/json",
          ...(options.headers || {})
        },
        signal: controleur.signal
      });

      if (reponse.redirected || reponse.status === 401) {
        throw new Error("Session expirée. Reconnectez-vous.");
      }

      if (reponse.status === 204) {
        return null;
      }

      const type = reponse.headers.get("content-type") ?? "";
      const resultat = type.includes("application/json")
        ? await reponse.json()
        : null;

      if (!reponse.ok) {
        throw new Error(
          resultat?.message ||
          resultat?.detail ||
          "Opération refusée (HTTP " + reponse.status + ")."
        );
      }

      return resultat;

    } finally {
      clearTimeout(delai);
    }
  }

  async function ecrire(methode, url, corps) {
    const csrf = await demanderJson("/api/csrf");

    if (!csrf?.headerName || !csrf?.token) {
      throw new Error("Session expirée. Reconnectez-vous.");
    }

    return demanderJson(url, {
      method: methode,
      headers: {
        "Content-Type": "application/json",
        [csrf.headerName]: csrf.token
      },
      body: corps === undefined ? undefined : JSON.stringify(corps)
    });
  }

  // ---------------------------------------------------------------
  // Formulaire
  // ---------------------------------------------------------------

  function remplirTaches(selection = "") {
    choixTache.replaceChildren(
      new Option(
        taches.length ? "Choisissez une tâche…" : "Aucune tâche disponible",
        ""
      )
    );

    for (const tache of taches) {
      choixTache.add(new Option(
        tache.codeProjet + " — " + tache.nomTache +
          (tache.enRetard ? " (en retard)" : ""),
        String(tache.idTache)
      ));
    }

    choixTache.value = selection;
    signalerRetard();
  }

  function signalerRetard() {
    const tache = taches.find(
      t => String(t.idTache) === choixTache.value
    );

    $("taskRetard").classList.toggle("d-none", !tache?.enRetard);
  }

  function reinitialiser() {
    idEnModification = null;
    formulaire.reset();
    remplirTaches();
    champDate.value = aujourdHui();
    champDate.max = aujourdHui();
    $("saisieTitre").textContent = "Nouvelle saisie";
    enregistrer.innerHTML = '<i class="bi bi-check2 me-1"></i>Enregistrer';
  }

  function controles() {
    champs.disabled = ecriture || !taches.length;
    $("saisieAucuneTache").classList.toggle("d-none", taches.length > 0);
  }

  function lireFormulaire() {
    const idTache = Number(choixTache.value);
    const duree = Number(champDuree.value);
    const note = champNote.value.trim();

    if (!Number.isInteger(idTache) || idTache <= 0) {
      throw new Error("Choisissez une tâche.");
    }

    if (!champDate.value) {
      throw new Error("La date est obligatoire.");
    }

    if (champDate.value > aujourdHui()) {
      throw new Error("Les heures ne peuvent pas être saisies pour une date future.");
    }

    if (!Number.isFinite(duree) || duree <= 0 || duree > 24) {
      throw new Error("La durée doit être comprise entre 0,25 et 24 heures.");
    }

    if (!note) {
      throw new Error("La note est obligatoire : décrivez le travail effectué.");
    }

    return {
      idTache,
      dateTravail: champDate.value,
      heures: duree,
      note
    };
  }

  async function soumettre(event) {
    event.preventDefault();

    if (ecriture) return;

    cacherMessages();

    let donnees;

    try {
      donnees = lireFormulaire();
    } catch (faute) {
      montrer(erreur, faute.message);
      return;
    }

    ecriture = true;
    controles();

    try {
      if (idEnModification) {
        await ecrire("PUT", "/api/saisies/" + idEnModification, donnees);
        montrer(succes, "Saisie modifiée.");
      } else {
        await ecrire("POST", "/api/saisies", donnees);
        montrer(succes, "Saisie enregistrée.");
      }

      reinitialiser();
      await chargerSaisies();

    } catch (faute) {
      montrer(erreur, messageErreur(faute));

    } finally {
      ecriture = false;
      controles();
    }
  }

  function preparerModification(saisie) {
    cacherMessages();

    // Une tâche terminée depuis n'est plus proposée : on la garde visible.
    if (!taches.some(t => t.idTache === saisie.idTache)) {
      montrer(
        erreur,
        "La tâche « " + saisie.nomTache + " » n'accepte plus de saisie. " +
        "Vous pouvez seulement supprimer cette ligne."
      );
      return;
    }

    idEnModification = saisie.idSaisie;
    remplirTaches(String(saisie.idTache));
    champDate.value = saisie.dateTravail;
    champDuree.value = saisie.heures;
    champNote.value = saisie.note;

    $("saisieTitre").textContent = "Modifier la saisie du " + dateFormatee(saisie.dateTravail);
    enregistrer.innerHTML = '<i class="bi bi-check2 me-1"></i>Mettre à jour';
    formulaire.scrollIntoView({ behavior: "smooth", block: "start" });
    choixTache.focus();
  }

  async function supprimer(saisie) {
    const confirme = window.confirm(
      "Supprimer la saisie de " + heures(saisie.heures) +
      " du " + dateFormatee(saisie.dateTravail) +
      " sur « " + saisie.nomTache + " » ?"
    );

    if (!confirme || ecriture) return;

    cacherMessages();
    ecriture = true;
    controles();

    try {
      await ecrire("DELETE", "/api/saisies/" + saisie.idSaisie);

      if (idEnModification === saisie.idSaisie) {
        reinitialiser();
      }

      montrer(succes, "Saisie supprimée.");
      await chargerSaisies();

    } catch (faute) {
      montrer(erreur, messageErreur(faute));

    } finally {
      ecriture = false;
      controles();
    }
  }

  // ---------------------------------------------------------------
  // Tableau des saisies récentes
  // ---------------------------------------------------------------

  function messageTableau(texte) {
    const ligne = element("tr");
    const cellule = element("td", "text-center py-5 text-muted", texte);
    cellule.colSpan = 7;
    ligne.appendChild(cellule);
    tableau.replaceChildren(ligne);
  }

  function afficherSaisies() {
    const total = saisies.reduce((somme, s) => somme + Number(s.heures), 0);

    $("saisiesResume").textContent =
      saisies.length
        ? saisies.length + " saisie(s) · " + heures(total) + " sur les 60 derniers jours"
        : "Vos heures des 60 derniers jours";

    if (!saisies.length) {
      messageTableau("Aucune saisie de temps sur les 60 derniers jours.");
      return;
    }

    const fragment = document.createDocumentFragment();

    for (const saisie of saisies) {
      const ligne = element("tr");

      const celluleProjet = element("td");
      celluleProjet.append(
        element("span", "project-code d-block", saisie.codeProjet),
        element("small", "text-muted d-block", saisie.titreProjet)
      );

      const note = element("td", "", saisie.note);
      note.style.whiteSpace = "pre-wrap";
      note.style.overflowWrap = "anywhere";

      const definition = statutsFeuille[saisie.statutFeuille] ||
        [saisie.statutFeuille, "badge-brouillon"];
      const statut = element("td");
      statut.appendChild(element("span", "badge " + definition[1], definition[0]));

      const actions = element("td", "text-end text-nowrap");

      if (saisie.modifiable) {
        const modifier = element("button", "btn-icon me-1");
        modifier.type = "button";
        modifier.title = "Modifier";
        modifier.setAttribute("aria-label", "Modifier la saisie");
        modifier.innerHTML = '<i class="bi bi-pencil"></i>';
        modifier.addEventListener("click", () => preparerModification(saisie));

        const retirer = element("button", "btn-icon danger");
        retirer.type = "button";
        retirer.title = "Supprimer";
        retirer.setAttribute("aria-label", "Supprimer la saisie");
        retirer.innerHTML = '<i class="bi bi-trash"></i>';
        retirer.addEventListener("click", () => supprimer(saisie));

        actions.append(modifier, retirer);
      } else {
        const verrou = element("small", "text-muted");
        verrou.innerHTML = '<i class="bi bi-lock me-1"></i>';
        verrou.append(saisie.statutFeuille === "APPROUVEE" ? "Verrouillée" : "En vérification");
        actions.appendChild(verrou);
      }

      ligne.append(
        element("td", "text-nowrap", dateFormatee(saisie.dateTravail)),
        element("td", "cell-title", saisie.nomTache),
        celluleProjet,
        element("td", "fw-bold text-nowrap", heures(saisie.heures)),
        note,
        statut,
        actions
      );

      fragment.appendChild(ligne);
    }

    tableau.replaceChildren(fragment);
  }

  // ---------------------------------------------------------------
  // Chargement
  // ---------------------------------------------------------------

  async function chargerSaisies() {
    const resultat = await demanderJson("/api/saisies");

    if (!Array.isArray(resultat)) {
      throw new Error("Liste des saisies invalide.");
    }

    saisies = resultat;
    afficherSaisies();
  }

  async function charger() {
    cacherMessages();
    messageTableau("Chargement des saisies…");

    try {
      const resultat = await demanderJson("/api/saisies/taches");

      if (!Array.isArray(resultat)) {
        throw new Error("Liste des tâches invalide.");
      }

      taches = resultat;
      reinitialiser();
      controles();

      await chargerSaisies();

    } catch (faute) {
      montrer(erreur, messageErreur(faute));
      messageTableau("Saisies indisponibles.");
      controles();
    }
  }

  formulaire.addEventListener("submit", soumettre);
  choixTache.addEventListener("change", signalerRetard);

  annuler.addEventListener("click", () => {
    cacherMessages();
    reinitialiser();
  });

  window.addEventListener("pageshow", event => {
    if (event.persisted) charger();
  });

  charger();
})();
