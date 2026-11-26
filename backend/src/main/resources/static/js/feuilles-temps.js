(() => {
  "use strict";

  // Feuille hebdomadaire de l'employé et soumission (L1.3).
  // Le serveur revérifie le statut et le propriétaire de la feuille.

  const $ = id => document.getElementById(id);
  const lignes = $("feuilleLignes");

  if (!lignes) return;

  const choixProjet = $("feuilleProjet");
  const soumettreBouton = $("feuilleSoumettre");
  const erreur = $("feuilleErreur");
  const succes = $("feuilleSucces");

  const statuts = {
    BROUILLON: ["Brouillon", "badge-brouillon"],
    SOUMISE: ["Soumise", "badge-soumise"],
    REJETEE: ["Rejetée", "badge-rejetee"],
    APPROUVEE: ["Approuvée", "badge-approuvee"]
  };

  const jours = ["Lun.", "Mar.", "Mer.", "Jeu.", "Ven.", "Sam.", "Dim."];

  const parametres = new URLSearchParams(window.location.search);

  let lundi = lundiDe(parametres.get("semaine") || aujourdHui());
  let projetDemande = parametres.get("projet") || "";
  let semaine = null;
  let ecriture = false;

  // ---------------------------------------------------------------
  // Dates (chaînes AAAA-MM-JJ, calculées en UTC pour éviter les décalages)
  // ---------------------------------------------------------------

  function aujourdHui() {
    const maintenant = new Date();
    maintenant.setMinutes(maintenant.getMinutes() - maintenant.getTimezoneOffset());
    return maintenant.toISOString().slice(0, 10);
  }

  function versDate(iso) {
    const [a, m, j] = iso.split("-").map(Number);
    return new Date(Date.UTC(a, m - 1, j));
  }

  function versIso(date) {
    return date.toISOString().slice(0, 10);
  }

  function ajouterJours(iso, nombre) {
    const date = versDate(iso);
    date.setUTCDate(date.getUTCDate() + nombre);
    return versIso(date);
  }

  function lundiDe(iso) {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(iso)) iso = aujourdHui();
    const jour = (versDate(iso).getUTCDay() + 6) % 7; // 0 = lundi
    return ajouterJours(iso, -jour);
  }

  function dateCourte(iso) {
    return versDate(iso).toLocaleDateString("fr-CA", {
      day: "numeric", month: "short", timeZone: "UTC"
    });
  }

  function dateLongue(iso) {
    return versDate(iso).toLocaleDateString("fr-CA", {
      day: "numeric", month: "long", year: "numeric", timeZone: "UTC"
    });
  }

  function dateHeure(valeur) {
    if (!valeur) return "";
    const date = new Date(valeur);
    return Number.isNaN(date.getTime())
      ? ""
      : date.toLocaleString("fr-CA", { dateStyle: "medium", timeStyle: "short" });
  }

  // ---------------------------------------------------------------
  // Outils
  // ---------------------------------------------------------------

  function element(tag, classe = "", contenu = "") {
    const resultat = document.createElement(tag);
    resultat.className = classe;
    resultat.textContent = String(contenu);
    return resultat;
  }

  function heures(valeur) {
    const nombre = Number(valeur);
    return nombre
      ? nombre.toLocaleString("fr-CA", { maximumFractionDigits: 2 }) + " h"
      : "—";
  }

  function heuresTotal(valeur) {
    return Number(valeur).toLocaleString("fr-CA", { maximumFractionDigits: 2 }) + " h";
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
        headers: { Accept: "application/json", ...(options.headers || {}) },
        signal: controleur.signal
      });

      if (reponse.redirected || reponse.status === 401) {
        throw new Error("Session expirée. Reconnectez-vous.");
      }

      const type = reponse.headers.get("content-type") ?? "";
      const resultat = type.includes("application/json") ? await reponse.json() : null;

      if (!reponse.ok) {
        throw new Error(
          resultat?.message || "Opération refusée (HTTP " + reponse.status + ")."
        );
      }

      return resultat;

    } finally {
      clearTimeout(delai);
    }
  }

  // ---------------------------------------------------------------
  // Affichage
  // ---------------------------------------------------------------

  function afficherEntete() {
    const entete = $("feuilleEntete");
    const cellules = [element("th", "text-start", "Tâche")];

    jours.forEach((jour, index) => {
      const th = element("th", "", jour);
      th.scope = "col";
      th.appendChild(element("small", "d-block fw-normal text-muted",
        dateCourte(ajouterJours(lundi, index))));
      cellules.push(th);
    });

    cellules.push(element("th", "", "Total"));
    entete.replaceChildren(...cellules);

    $("semaineLibelle").textContent =
      dateCourte(lundi) + " — " + dateLongue(ajouterJours(lundi, 6));

    // Pas de semaine future : les heures ne se saisissent pas à l'avance.
    $("semaineSuivante").disabled = lundi >= lundiDe(aujourdHui());
  }

  function messageLignes(titre, precision = "") {
    const ligne = element("tr");
    const cellule = element("td", "text-center py-5");
    cellule.colSpan = 9;
    cellule.appendChild(element("p", "fw-semibold mb-1", titre));
    if (precision) cellule.appendChild(element("p", "text-muted mb-0", precision));
    ligne.appendChild(cellule);
    lignes.replaceChildren(ligne);
  }

  function feuilleChoisie() {
    return semaine?.feuilles.find(f => String(f.idProjet) === choixProjet.value) || null;
  }

  function afficherFeuille() {
    const feuille = feuilleChoisie();
    const badge = $("feuilleStatut");
    const motif = $("feuilleMotif");
    const totaux = $("feuilleTotaux");

    motif.classList.add("d-none");
    $("totalSemaine").textContent = heuresTotal(semaine?.totalSemaine ?? 0);

    if (!feuille) {
      badge.classList.add("d-none");
      $("feuilleSousTitre").textContent = "Aucune heure saisie cette semaine.";
      $("totalProjet").textContent = "0 h";
      totaux.replaceChildren();
      soumettreBouton.disabled = true;
      messageLignes(
        "Aucune feuille pour cette semaine",
        "Une feuille est créée automatiquement dès votre première saisie d'heures."
      );
      return;
    }

    const definition = statuts[feuille.statutFeuille] || [feuille.statutFeuille, "badge-brouillon"];
    badge.className = "badge " + definition[1];
    badge.textContent = definition[0];

    let sousTitre = feuille.codeProjet + " — " + feuille.titreProjet;

    if (feuille.statutFeuille === "SOUMISE") {
      sousTitre += " · soumise le " + dateHeure(feuille.dateSoumission);
    } else if (feuille.statutFeuille === "APPROUVEE") {
      sousTitre += " · approuvée" +
        (feuille.approbateur ? " par " + feuille.approbateur : "") +
        " le " + dateHeure(feuille.dateDecision);
    } else if (feuille.statutFeuille === "REJETEE") {
      sousTitre += " · rejetée" +
        (feuille.approbateur ? " par " + feuille.approbateur : "") +
        " le " + dateHeure(feuille.dateDecision);
    }

    $("feuilleSousTitre").textContent = sousTitre;

    if (feuille.statutFeuille === "REJETEE" && feuille.motifRejet) {
      motif.textContent = "Motif du rejet : " + feuille.motifRejet +
        " — Corrigez vos saisies, puis soumettez à nouveau la feuille.";
      motif.classList.remove("d-none");
    }

    // Lignes : une par tâche.
    const fragment = document.createDocumentFragment();

    for (const ligne of feuille.lignes) {
      const tr = element("tr");
      tr.appendChild(element("td", "text-start cell-title", ligne.nomTache));
      for (const valeur of ligne.jours) {
        tr.appendChild(element("td", Number(valeur) ? "" : "text-muted", heures(valeur)));
      }
      tr.appendChild(element("td", "fw-bold", heuresTotal(ligne.total)));
      fragment.appendChild(tr);
    }

    if (feuille.lignes.length) {
      lignes.replaceChildren(fragment);
    } else {
      messageLignes("Aucune saisie sur cette feuille.");
    }

    // Pied : total par jour.
    const pied = [element("td", "text-start", "Total par jour")];
    for (const valeur of feuille.totauxJours) {
      pied.push(element("td", "", heures(valeur)));
    }
    pied.push(element("td", "", heuresTotal(feuille.total)));
    totaux.replaceChildren(...pied);

    $("totalProjet").textContent = heuresTotal(feuille.total);

    soumettreBouton.disabled = ecriture || !feuille.soumettable;

    $("feuilleAide").textContent = feuille.soumettable
      ? "Vérifiez vos heures avant de soumettre : vous ne pourrez plus les modifier ensuite."
      : feuille.statutFeuille === "APPROUVEE"
        ? "Feuille approuvée et verrouillée définitivement."
        : feuille.statutFeuille === "SOUMISE"
          ? "Feuille en attente de vérification par le gestionnaire du projet."
          : "Les heures se saisissent depuis la page « Saisie du temps ».";
  }

  function remplirProjets() {
    const precedent = choixProjet.value || projetDemande;
    projetDemande = "";

    choixProjet.replaceChildren();

    if (!semaine.feuilles.length) {
      choixProjet.add(new Option("Aucune feuille cette semaine", ""));
      choixProjet.disabled = true;
      return;
    }

    for (const feuille of semaine.feuilles) {
      const statut = statuts[feuille.statutFeuille]?.[0] || feuille.statutFeuille;
      choixProjet.add(new Option(
        feuille.codeProjet + " — " + feuille.titreProjet + " (" + statut + ")",
        String(feuille.idProjet)
      ));
    }

    if (semaine.feuilles.some(f => String(f.idProjet) === precedent)) {
      choixProjet.value = precedent;
    }

    choixProjet.disabled = semaine.feuilles.length < 2;
  }

  function mettreAJourAdresse() {
    const adresse = new URL(window.location.href);
    adresse.searchParams.set("semaine", lundi);
    if (choixProjet.value) {
      adresse.searchParams.set("projet", choixProjet.value);
    } else {
      adresse.searchParams.delete("projet");
    }
    window.history.replaceState(null, "", adresse);
  }

  // ---------------------------------------------------------------
  // Chargement et soumission
  // ---------------------------------------------------------------

  async function charger() {
    afficherEntete();
    messageLignes("Chargement de la feuille…");
    erreur.classList.add("d-none");

    try {
      const resultat = await demanderJson("/api/feuilles/semaine?date=" + lundi);

      if (!resultat || !Array.isArray(resultat.feuilles)) {
        throw new Error("Feuille de temps invalide.");
      }

      semaine = resultat;
      remplirProjets();
      afficherFeuille();
      mettreAJourAdresse();

    } catch (faute) {
      semaine = null;
      montrer(erreur, messageErreur(faute));
      messageLignes("Feuille indisponible.");
      soumettreBouton.disabled = true;
    }
  }

  async function soumettre() {
    const feuille = feuilleChoisie();

    if (!feuille || ecriture) return;

    const confirme = window.confirm(
      "Soumettre la feuille " + feuille.codeProjet +
      " de la semaine du " + dateLongue(lundi) +
      " (" + heuresTotal(feuille.total) + ") ?\n\n" +
      "Vous ne pourrez plus modifier ces heures, sauf si le gestionnaire rejette la feuille."
    );

    if (!confirme) return;

    cacherMessages();
    ecriture = true;
    soumettreBouton.disabled = true;

    try {
      const csrf = await demanderJson("/api/csrf");

      if (!csrf?.headerName || !csrf?.token) {
        throw new Error("Session expirée. Reconnectez-vous.");
      }

      await demanderJson("/api/feuilles/" + feuille.idFeuille + "/soumettre", {
        method: "POST",
        headers: { [csrf.headerName]: csrf.token }
      });

      montrer(succes, "Feuille " + feuille.codeProjet + " soumise au gestionnaire du projet.");
      await charger();

    } catch (faute) {
      montrer(erreur, messageErreur(faute));

    } finally {
      ecriture = false;
      afficherFeuille();
    }
  }

  function changerSemaine(decalage) {
    cacherMessages();
    lundi = ajouterJours(lundi, decalage * 7);
    charger();
  }

  $("semainePrecedente").addEventListener("click", () => changerSemaine(-1));
  $("semaineSuivante").addEventListener("click", () => changerSemaine(1));

  $("semaineCourante").addEventListener("click", () => {
    cacherMessages();
    lundi = lundiDe(aujourdHui());
    charger();
  });

  choixProjet.addEventListener("change", () => {
    cacherMessages();
    afficherFeuille();
    mettreAJourAdresse();
  });

  soumettreBouton.addEventListener("click", soumettre);

  window.addEventListener("pageshow", event => {
    if (event.persisted) charger();
  });

  charger();
})();
