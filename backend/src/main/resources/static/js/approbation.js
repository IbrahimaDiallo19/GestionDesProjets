(() => {
  "use strict";

  // Approbation des feuilles de temps par le gestionnaire (L1.4).
  // Le serveur vérifie le responsable du projet et le statut à chaque décision.

  const $ = id => document.getElementById(id);
  const liste = $("listeFeuilles");

  if (!liste) return;

  const filtres = {
    employe: $("filtreEmploye"),
    semaine: $("filtreSemaine"),
    projet: $("filtreProjet"),
    statut: $("filtreStatut")
  };

  const boutonApprouver = $("boutonApprouver");
  const boutonRejeter = $("boutonRejeter");
  const erreur = $("approbationErreur");
  const succes = $("approbationSucces");
  const modal = $("rejetModal");

  const statuts = {
    BROUILLON: ["Brouillon", "badge-brouillon"],
    SOUMISE: ["Soumise", "badge-soumise"],
    REJETEE: ["Rejetée", "badge-rejetee"],
    APPROUVEE: ["Approuvée", "badge-approuvee"]
  };

  const jours = ["Lun.", "Mar.", "Mer.", "Jeu.", "Ven.", "Sam.", "Dim."];

  let feuilles = [];
  let selection = null;   // idFeuille sélectionnée
  let detail = null;      // détail chargé
  let versionDetail = 0;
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

  function versDate(iso) {
    const [a, m, j] = iso.split("-").map(Number);
    return new Date(Date.UTC(a, m - 1, j));
  }

  function ajouterJours(iso, nombre) {
    const date = versDate(iso);
    date.setUTCDate(date.getUTCDate() + nombre);
    return date.toISOString().slice(0, 10);
  }

  function dateCourte(iso) {
    return versDate(iso).toLocaleDateString("fr-CA", {
      day: "numeric", month: "short", timeZone: "UTC"
    });
  }

  function semaineLibelle(lundi) {
    return dateCourte(lundi) + " — " + versDate(ajouterJours(lundi, 6))
      .toLocaleDateString("fr-CA", { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });
  }

  function dateHeure(valeur) {
    if (!valeur) return "—";
    const date = new Date(valeur);
    return Number.isNaN(date.getTime())
      ? "—"
      : date.toLocaleString("fr-CA", { dateStyle: "medium", timeStyle: "short" });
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

  function badge(code) {
    const definition = statuts[code] || [code, "badge-brouillon"];
    return element("span", "badge " + definition[1], definition[0]);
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
        throw new Error(resultat?.message || "Opération refusée (HTTP " + reponse.status + ").");
      }

      return resultat;

    } finally {
      clearTimeout(delai);
    }
  }

  async function ecrire(url, corps) {
    const csrf = await demanderJson("/api/csrf");

    if (!csrf?.headerName || !csrf?.token) {
      throw new Error("Session expirée. Reconnectez-vous.");
    }

    return demanderJson(url, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        [csrf.headerName]: csrf.token
      },
      body: corps === undefined ? undefined : JSON.stringify(corps)
    });
  }

  // ---------------------------------------------------------------
  // Liste et filtres
  // ---------------------------------------------------------------

  function remplirFiltre(select, entrees, premier) {
    const ancien = select.value;
    select.replaceChildren(new Option(premier, ""));
    for (const [valeur, libelle] of entrees) {
      select.add(new Option(libelle, String(valeur)));
    }
    if ([...select.options].some(o => o.value === ancien)) select.value = ancien;
  }

  function remplirFiltres() {
    const employes = new Map(feuilles.map(f => [f.idEmploye, f.employe]));
    const semaines = new Map(feuilles.map(f => [f.semaineDebut, semaineLibelle(f.semaineDebut)]));
    const projets = new Map(feuilles.map(f => [f.idProjet, f.codeProjet + " — " + f.titreProjet]));

    remplirFiltre(filtres.employe, [...employes].sort((a, b) => a[1].localeCompare(b[1], "fr")), "Tous les employés");
    remplirFiltre(filtres.semaine, [...semaines].sort((a, b) => b[0].localeCompare(a[0])), "Toutes les semaines");
    remplirFiltre(filtres.projet, [...projets], "Tous mes projets");

    for (const select of Object.values(filtres)) select.disabled = false;
  }

  function visibles() {
    return feuilles.filter(f =>
      (!filtres.employe.value || String(f.idEmploye) === filtres.employe.value) &&
      (!filtres.semaine.value || f.semaineDebut === filtres.semaine.value) &&
      (!filtres.projet.value || String(f.idProjet) === filtres.projet.value) &&
      (!filtres.statut.value || f.statutFeuille === filtres.statut.value)
    );
  }

  function afficherListe() {
    const resultat = visibles();

    $("listeCompte").textContent = resultat.length + " résultat(s)";

    if (!resultat.length) {
      const vide = element("div", "text-center px-3 py-5");
      vide.innerHTML = '<i class="bi bi-inbox display-5 text-muted" aria-hidden="true"></i>';
      vide.append(
        element("h2", "h5 mt-3 mb-2",
          filtres.statut.value === "SOUMISE" ? "Aucune feuille à approuver" : "Aucune feuille"),
        element("p", "text-muted small mb-0",
          "Les feuilles soumises par les employés de vos projets apparaîtront ici.")
      );
      liste.replaceChildren(vide);
      return;
    }

    const fragment = document.createDocumentFragment();

    for (const feuille of resultat) {
      const item = element("button", "sheet-item w-100 border-0 border-bottom text-start bg-transparent");
      item.type = "button";
      item.dataset.id = String(feuille.idFeuille);

      if (feuille.idFeuille === selection) item.classList.add("active");

      const initiales = feuille.employe.split(" ")
        .map(mot => mot.charAt(0)).join("").slice(0, 2).toUpperCase();

      const avatar = element("span", "avatar avatar-" + (feuille.idEmploye % 6), initiales);

      const texte = element("div", "flex-grow-1");
      texte.append(
        element("strong", "", feuille.employe),
        element("small", "", semaineLibelle(feuille.semaineDebut) + " · " + feuille.codeProjet),
        badge(feuille.statutFeuille)
      );

      item.append(avatar, texte, element("strong", "text-nowrap", heuresTotal(feuille.total)));
      fragment.appendChild(item);
    }

    liste.replaceChildren(fragment);
  }

  // ---------------------------------------------------------------
  // Détail
  // ---------------------------------------------------------------

  function viderDetail() {
    detail = null;
    $("detailVide").classList.remove("d-none");
    $("detailContenu").classList.add("d-none");
    $("detailMotif").classList.add("d-none");
    $("detailStatut").classList.add("d-none");
    $("detailTitre").textContent = "Détail de la feuille";
    $("detailSousTitre").textContent = "Aucune feuille sélectionnée";
    boutonApprouver.disabled = true;
    boutonRejeter.disabled = true;
  }

  function afficherDetail() {
    const feuille = detail.feuille;

    $("detailVide").classList.add("d-none");
    $("detailContenu").classList.remove("d-none");

    $("detailTitre").textContent = detail.employe;
    $("detailSousTitre").textContent =
      semaineLibelle(feuille.semaineDebut) + " · " + feuille.codeProjet + " — " + feuille.titreProjet;

    const statut = $("detailStatut");
    const definition = statuts[feuille.statutFeuille];
    statut.className = "badge " + definition[1];
    statut.textContent = definition[0];

    const motif = $("detailMotif");
    motif.className = "alert alert-danger rounded-0 mb-0 d-none";
    if (feuille.statutFeuille === "REJETEE" && feuille.motifRejet) {
      motif.textContent = "Rejetée le " + dateHeure(feuille.dateDecision) + " : " + feuille.motifRejet;
      motif.classList.remove("d-none");
    } else if (feuille.statutFeuille === "APPROUVEE") {
      motif.className = "alert alert-success rounded-0 mb-0";
      motif.textContent = "Approuvée" + (feuille.approbateur ? " par " + feuille.approbateur : "") +
        " le " + dateHeure(feuille.dateDecision) + " · feuille verrouillée.";
    }

    $("detailTotal").textContent = heuresTotal(feuille.total);
    $("detailTaches").textContent = String(feuille.lignes.length);
    $("detailSoumission").textContent = dateHeure(feuille.dateSoumission);

    // Grille
    const entete = [element("th", "text-start", "Tâche")];
    jours.forEach((jour, index) => {
      const th = element("th", "", jour);
      th.appendChild(element("small", "d-block fw-normal text-muted",
        dateCourte(ajouterJours(feuille.semaineDebut, index))));
      entete.push(th);
    });
    entete.push(element("th", "", "Total"));
    $("detailEntete").replaceChildren(...entete);

    const lignes = document.createDocumentFragment();
    for (const ligne of feuille.lignes) {
      const tr = element("tr");
      tr.appendChild(element("td", "text-start cell-title", ligne.nomTache));
      for (const valeur of ligne.jours) {
        tr.appendChild(element("td", Number(valeur) ? "" : "text-muted", heures(valeur)));
      }
      tr.appendChild(element("td", "fw-bold", heuresTotal(ligne.total)));
      lignes.appendChild(tr);
    }
    $("detailLignes").replaceChildren(lignes);

    const pied = [element("td", "text-start", "Total par jour")];
    for (const valeur of feuille.totauxJours) pied.push(element("td", "", heures(valeur)));
    pied.push(element("td", "", heuresTotal(feuille.total)));
    $("detailTotaux").replaceChildren(...pied);

    // Notes
    const notes = document.createDocumentFragment();
    for (const saisie of detail.saisies) {
      const li = element("li", "mb-1");
      li.append(
        element("strong", "", dateCourte(saisie.dateTravail) + " · " + saisie.nomTache +
          " · " + heuresTotal(saisie.heures) + " : "),
        document.createTextNode(saisie.note)
      );
      li.style.overflowWrap = "anywhere";
      notes.appendChild(li);
    }
    $("detailNotes").replaceChildren(notes);

    boutonApprouver.disabled = ecriture || !detail.decisionPossible;
    boutonRejeter.disabled = ecriture || !detail.decisionPossible;
  }

  async function ouvrir(idFeuille) {
    const version = ++versionDetail;
    selection = idFeuille;
    afficherListe();

    $("detailSousTitre").textContent = "Chargement…";
    boutonApprouver.disabled = true;
    boutonRejeter.disabled = true;

    try {
      const resultat = await demanderJson("/api/approbations/" + idFeuille);
      if (version !== versionDetail) return;
      detail = resultat;
      afficherDetail();

    } catch (faute) {
      if (version !== versionDetail) return;
      viderDetail();
      montrer(erreur, messageErreur(faute));
    }
  }

  // ---------------------------------------------------------------
  // Décisions
  // ---------------------------------------------------------------

  function mettreAJourFeuille(nouveau) {
    const resume = feuilles.find(f => f.idFeuille === selection);
    if (resume) {
      resume.statutFeuille = nouveau.feuille.statutFeuille;
      resume.dateDecision = nouveau.feuille.dateDecision;
    }
    detail = nouveau;
    afficherDetail();
    afficherListe();
    actualiserCompteur();
  }

  async function approuver() {
    if (!detail || ecriture) return;

    const feuille = detail.feuille;
    const confirme = window.confirm(
      "Approuver la feuille de " + detail.employe + " (" + feuille.codeProjet +
      ", semaine du " + semaineLibelle(feuille.semaineDebut) + ", " + heuresTotal(feuille.total) + ") ?\n\n" +
      "La feuille et ses saisies seront verrouillées définitivement."
    );
    if (!confirme) return;

    cacherMessages();
    ecriture = true;
    afficherDetail();

    try {
      const resultat = await ecrire("/api/approbations/" + selection + "/approuver");
      ecriture = false;
      mettreAJourFeuille(resultat);
      montrer(succes, "Feuille de " + detail.employe + " approuvée et verrouillée.");

    } catch (faute) {
      ecriture = false;
      montrer(erreur, messageErreur(faute));
      ouvrir(selection);
    }
  }

  function ouvrirRejet() {
    if (!detail || !window.bootstrap) return;

    $("rejetResume").textContent = detail.employe + " · " + detail.feuille.codeProjet +
      " · semaine du " + semaineLibelle(detail.feuille.semaineDebut) +
      ". La feuille sera renvoyée à l'employé pour correction.";
    $("rejetMotif").value = "";
    $("rejetErreur").classList.add("d-none");

    bootstrap.Modal.getOrCreateInstance(modal).show();
  }

  async function rejeter(event) {
    event.preventDefault();
    if (!detail || ecriture) return;

    const motif = $("rejetMotif").value.trim();
    const zone = $("rejetErreur");

    if (!motif) {
      montrer(zone, "Le motif est obligatoire : indiquez ce que l'employé doit corriger.");
      return;
    }

    ecriture = true;
    $("rejetConfirmer").disabled = true;
    zone.classList.add("d-none");

    try {
      const resultat = await ecrire("/api/approbations/" + selection + "/rejeter", { motif });
      bootstrap.Modal.getOrCreateInstance(modal).hide();
      ecriture = false;
      mettreAJourFeuille(resultat);
      cacherMessages();
      montrer(succes, "Feuille rejetée et renvoyée à " + detail.employe + ".");

    } catch (faute) {
      montrer(zone, messageErreur(faute));

    } finally {
      ecriture = false;
      $("rejetConfirmer").disabled = false;
      if (detail) afficherDetail();
    }
  }

  // ---------------------------------------------------------------
  // Chargement
  // ---------------------------------------------------------------

  async function actualiserCompteur() {
    try {
      const resultat = await demanderJson("/api/approbations/compteur");
      const compteur = document.querySelector("#navApprobation .nav-count");
      if (compteur && Number.isInteger(resultat?.soumises)) {
        compteur.textContent = String(resultat.soumises);
      }
    } catch {
      // Le compteur est secondaire : la page reste utilisable.
    }
  }

  async function charger() {
    cacherMessages();

    try {
      const resultat = await demanderJson("/api/approbations");
      if (!Array.isArray(resultat)) throw new Error("Liste des feuilles invalide.");

      feuilles = resultat;
      remplirFiltres();
      afficherListe();
      actualiserCompteur();

      // Ouvre la première feuille à approuver, s'il y en a une.
      const premiere = visibles()[0];
      if (premiere) {
        ouvrir(premiere.idFeuille);
      } else {
        viderDetail();
      }

    } catch (faute) {
      montrer(erreur, messageErreur(faute));
      liste.replaceChildren(element("p", "text-center text-muted px-3 py-5 mb-0", "Liste indisponible."));
      $("listeCompte").textContent = "—";
    }
  }

  liste.addEventListener("click", event => {
    const item = event.target.closest(".sheet-item[data-id]");
    if (!item) return;
    cacherMessages();
    ouvrir(Number(item.dataset.id));
  });

  for (const select of Object.values(filtres)) {
    select.addEventListener("change", afficherListe);
  }

  boutonApprouver.addEventListener("click", approuver);
  boutonRejeter.addEventListener("click", ouvrirRejet);
  $("rejetForm").addEventListener("submit", rejeter);

  window.addEventListener("pageshow", event => {
    if (event.persisted) charger();
  });

  charger();
})();
