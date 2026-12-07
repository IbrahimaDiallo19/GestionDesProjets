(() => {
  "use strict";
  const $ = id => document.getElementById(id);
  let modeles = [], profil = null, modeleSelectionne = null, occupe = false;
  const modales = ["creationModeleModal", "detailModeleModal", "dupliquerModeleModal", "supprimerModeleModal"];
  function ouvrir(id) { bootstrap.Modal.getOrCreateInstance($(id)).show(); }
  function fermer(id) { bootstrap.Modal.getOrCreateInstance($(id)).hide(); }
  function message(id, texte) { $(id).textContent = texte; $(id).classList.remove("d-none"); }
  function masquer(id) { $(id).classList.add("d-none"); }
  function normaliser(s) { return String(s ?? "").normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase(); }
  async function lire(url, options = {}) {
    const r = await fetch(url, {credentials: "same-origin", cache: "no-store", ...options});
    if (r.redirected || r.status === 401) throw new Error("Session expirée. Reconnectez-vous.");
    if (r.status === 204) return null;
    const type = r.headers.get("content-type") || "";
    const contenu = type.includes("application/json") ? await r.json() : null;
    if (!r.ok) throw new Error(contenu?.message || (r.status === 403 ? "Vous n'êtes pas autorisé à effectuer cette opération." : "Opération impossible (HTTP " + r.status + ")."));
    if (contenu === null) throw new Error("Réponse du serveur inattendue.");
    return contenu;
  }
  async function ecrire(url, method, donnees) {
    const csrf = await lire("/api/csrf");
    if (!csrf.token || !csrf.headerName) throw new Error("Jeton de sécurité indisponible. Rechargez la page.");
    return lire(url, {method, headers: {"Content-Type": "application/json", Accept: "application/json", [csrf.headerName]: csrf.token}, body: JSON.stringify(donnees)});
  }
  function erreur(e) { return e instanceof TypeError ? "Impossible de joindre le serveur." : e.message; }
  function bloquer(valeur) {
    occupe = valeur;
    document.querySelectorAll("main button, .modal button").forEach(b => { b.disabled = valeur; });
  }
  function cellule(tr, texte) { const td = document.createElement("td"); td.textContent = texte; tr.appendChild(td); return td; }
  function afficher() {
    const q = normaliser($("rechercheModeles").value.trim());
    const visibles = modeles.filter(m => normaliser(m.nom + " " + m.codeModele + " " + m.prenomCreateur + " " + m.nomCreateur).includes(q));
    $("listeModeles").replaceChildren();
    $("compteurModeles").textContent = visibles.length + " modèle(s) sur " + modeles.length;
    if (!visibles.length) {
      const tr = document.createElement("tr"), td = cellule(tr, modeles.length ? "Aucun modèle ne correspond à la recherche." : "Aucun modèle enregistré. Créez-en un depuis la structure d'un projet.");
      td.colSpan = 4; td.className = "text-center text-muted py-5"; $("listeModeles").appendChild(tr); return;
    }
    for (const m of visibles) {
      const tr = document.createElement("tr"); const nom = cellule(tr, "");
      const titre = document.createElement("strong"); titre.className = "d-block"; titre.textContent = m.nom;
      const code = document.createElement("span"); code.className = "small text-muted"; code.textContent = m.codeModele; nom.append(titre, code);
      cellule(tr, m.prenomCreateur + " " + m.nomCreateur); cellule(tr, m.nombreTaches);
      const actions = cellule(tr, ""); actions.className = "text-end";
      for (const [action, texte, classe] of [["voir", "Voir la structure", "btn-outline-lag"], ["dupliquer", "Créer un projet", "btn-primary"], ["supprimer", "Supprimer", "btn-outline-danger"]]) {
        if (action === "supprimer" && !m.supprimable) continue;
        const b = document.createElement("button"); b.type = "button"; b.className = "btn btn-sm ms-2 mb-1 " + classe;
        b.textContent = texte; b.dataset.action = action; b.dataset.id = String(m.idModele); b.disabled = occupe;
        b.setAttribute("aria-label", texte + " : " + m.nom); actions.appendChild(b);
      }
      $("listeModeles").appendChild(tr);
    }
  }
  async function charger() { const resultat = await lire("/api/modeles"); if (!Array.isArray(resultat)) throw new Error("Liste des modèles invalide."); modeles = resultat; afficher(); }
  async function rafraichirApresEcriture() {
    try { await charger(); }
    catch(e) { message("modelesErreur", "L'opération a réussi, mais la liste n'a pas pu être actualisée. " + erreur(e)); }
  }
  $("actualiserModeles").addEventListener("click", async () => {
    if (occupe) return; bloquer(true); masquer("modelesErreur");
    try { await charger(); } catch(e) { message("modelesErreur", erreur(e)); } finally { bloquer(false); }
  });
  $("rechercheModeles").addEventListener("input", afficher);
  $("nouveauModele").addEventListener("click", async () => {
    if (occupe) return; bloquer(true); masquer("modelesErreur");
    try {
      const projets = await lire("/api/projets");
      const sources = projets.filter(p => p.modifiable);
      if (!sources.length) throw new Error("Créez d'abord un projet pour pouvoir en sauvegarder la structure.");
      $("creationModeleForm").reset(); masquer("creationModeleErreur");
      const select = $("modeleProjetSource"); select.replaceChildren(new Option("Choisir un projet", ""));
      sources.forEach(p => select.appendChild(new Option(p.codeProjet + " — " + p.titre, String(p.idProjet))));
      ouvrir("creationModeleModal");
    } catch(e) { message("modelesErreur", erreur(e)); } finally { bloquer(false); }
  });
  $("creationModeleForm").addEventListener("submit", async e => {
    e.preventDefault(); if (occupe || !e.currentTarget.reportValidity()) return;
    bloquer(true); masquer("creationModeleErreur"); masquer("modelesSucces");
    try {
      const r = await ecrire("/api/modeles", "POST", {idProjet: Number($("modeleProjetSource").value), nom: $("modeleNom").value.trim()});
      fermer("creationModeleModal"); await rafraichirApresEcriture(); message("modelesSucces", "Modèle enregistré : " + r.modele.nom + ". Le projet source est conservé.");
    } catch(e) { message("creationModeleErreur", erreur(e)); } finally { bloquer(false); }
  });
  function afficherStructure(detail) {
    $("detailModeleTitre").textContent = detail.modele.nom;
    $("detailModeleResume").textContent = detail.taches.length + " tâche(s) · " + detail.modele.codeModele;
    const cible = $("detailModeleStructure"); cible.replaceChildren();
    if (!detail.taches.length) { const p = document.createElement("p"); p.textContent = "Ce modèle ne contient aucune tâche."; cible.appendChild(p); return; }
    const liste = document.createElement("ul"); liste.className = "list-group list-group-flush";
    for (const t of detail.taches) {
      const li = document.createElement("li"); li.className = "list-group-item"; li.style.paddingLeft = (12 + Math.min(t.niveau - 1, 8) * 16) + "px";
      const titre = document.createElement("strong"); titre.className = "d-block"; titre.textContent = t.nomTache;
      const niveau = document.createElement("small"); niveau.className = "text-muted"; niveau.textContent = "Niveau " + t.niveau;
      li.append(titre, niveau); liste.appendChild(li);
    }
    cible.appendChild(liste);
  }
  $("listeModeles").addEventListener("click", async e => {
    const b = e.target.closest("button[data-action]"); if (!b || b.disabled || occupe) return;
    const m = modeles.find(m => m.idModele === Number(b.dataset.id)); if (!m) return;
    modeleSelectionne = m; masquer("modelesErreur");
    if (b.dataset.action === "supprimer") {
      $("supprimerModeleForm").reset(); $("confirmationModeleNom").setCustomValidity(""); masquer("supprimerModeleErreur");
      $("modeleSuppressionNom").textContent = m.nom; ouvrir("supprimerModeleModal"); return;
    }
    bloquer(true);
    try {
      if (b.dataset.action === "voir") { afficherStructure(await lire("/api/modeles/" + m.idModele)); ouvrir("detailModeleModal"); }
      else {
        $("dupliquerModeleForm").reset(); masquer("dupliquerModeleErreur");
        $("modeleDuplicationNom").textContent = "Modèle : " + m.nom;
        $("nouveauProjetFin").min = ""; $("nouveauProjetFin").setCustomValidity("");
        const admin = profil.codeRole === "ADMIN";
        $("nouveauProjetResponsableBloc").classList.toggle("d-none", !admin);
        $("nouveauProjetResponsable").required = admin;
        if (admin) {
          const utilisateurs = await lire("/api/utilisateurs");
          const select = $("nouveauProjetResponsable"); select.replaceChildren(new Option("Choisir un gestionnaire actif", ""));
          utilisateurs.filter(u => u.estActif && u.codeRole === "GESTIONNAIRE").forEach(u => select.appendChild(new Option(u.prenom + " " + u.nom, String(u.idUtilisateur))));
          if (select.options.length === 1) throw new Error("Créez ou activez un gestionnaire avant de créer un projet.");
        }
        ouvrir("dupliquerModeleModal");
      }
    } catch(e) { message("modelesErreur", erreur(e)); } finally { bloquer(false); }
  });
  function verifierDates() {
    const debut = $("nouveauProjetDebut").value, fin = $("nouveauProjetFin");
    if (debut) { const jour = new Date(debut + "T00:00:00Z"); jour.setUTCDate(jour.getUTCDate() + 1); fin.min = jour.toISOString().slice(0,10); }
    else fin.min = "";
    fin.setCustomValidity(debut && fin.value && fin.value <= debut ? "La date de fin doit être strictement postérieure à la date de début." : "");
  }
  $("nouveauProjetDebut").addEventListener("change", verifierDates);
  $("nouveauProjetFin").addEventListener("change", verifierDates);
  $("dupliquerModeleForm").addEventListener("submit", async e => {
    e.preventDefault(); verifierDates(); if (occupe || !modeleSelectionne || !e.currentTarget.reportValidity()) return;
    bloquer(true); masquer("dupliquerModeleErreur"); masquer("modelesSucces");
    const id = modeleSelectionne.idModele;
    try {
      const demande = {titre: $("nouveauProjetTitre").value.trim(), description: $("nouveauProjetDescription").value.trim(),
        heuresEstimeesTotales: Number($("nouveauProjetBudget").value), statutProjet: $("nouveauProjetStatut").value,
        dateDebut: $("nouveauProjetDebut").value, dateEcheance: $("nouveauProjetFin").value};
      if (profil.codeRole === "ADMIN") demande.idGestionnaire = Number($("nouveauProjetResponsable").value);
      const projet = await ecrire("/api/modeles/" + id + "/projets", "POST", demande);
      fermer("dupliquerModeleModal");
      message("modelesSucces", "Projet créé : " + projet.codeProjet + " — " + projet.titre + ". ");
      const lien = document.createElement("a"); lien.href = "taches.html?projet=" + encodeURIComponent(projet.idProjet); lien.textContent = "Ouvrir ses tâches"; lien.className = "alert-link"; $("modelesSucces").appendChild(lien);
    } catch(e) { message("dupliquerModeleErreur", erreur(e)); } finally { bloquer(false); }
  });
  $("confirmationModeleNom").addEventListener("input", () => $("confirmationModeleNom").setCustomValidity(""));
  $("supprimerModeleForm").addEventListener("submit", async e => {
    e.preventDefault(); if (occupe || !modeleSelectionne) return;
    const champ = $("confirmationModeleNom"); champ.setCustomValidity(champ.value.trim() === modeleSelectionne.nom ? "" : "Recopiez exactement le nom du modèle.");
    if (!e.currentTarget.reportValidity()) return;
    bloquer(true); masquer("supprimerModeleErreur"); masquer("modelesSucces");
    try {
      await ecrire("/api/modeles/" + modeleSelectionne.idModele, "DELETE", {confirmationNom: champ.value.trim()});
      fermer("supprimerModeleModal"); await rafraichirApresEcriture(); message("modelesSucces", "Modèle supprimé. Les projets déjà créés restent disponibles.");
    } catch(e) { message("supprimerModeleErreur", erreur(e)); } finally { bloquer(false); }
  });
  modales.forEach(id => $(id).addEventListener("hidden.bs.modal", () => {
    if (id === "supprimerModeleModal") { $("supprimerModeleForm").reset(); $("confirmationModeleNom").setCustomValidity(""); }
  }));
  (async () => {
    bloquer(true);
    try { profil = await lire("/api/moi"); await charger(); }
    catch(e) { message("modelesErreur", erreur(e)); }
    finally { bloquer(false); $("nouveauModele").disabled = !profil; }
  })();
})();
