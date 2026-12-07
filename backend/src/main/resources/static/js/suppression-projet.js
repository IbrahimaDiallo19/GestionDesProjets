(() => {
  "use strict";
  const $ = id => document.getElementById(id);
  const element = $("suppressionProjetModal");
  if (!element) return;
  const formulaire = $("suppressionProjetForm"), confirmation = $("suppressionConfirmationCode"), accepter = $("suppressionProjetAccepter");
  const confirmer = $("confirmerSuppressionProjet"), erreur = $("suppressionProjetErreur");
  const modal = bootstrap.Modal.getOrCreateInstance(element);
  let apercu = null, apresSuppression = null, enCours = false, generation = 0;
  function afficherErreur(message) { erreur.textContent = message; erreur.classList.remove("d-none"); }
  function texteErreur(e) { return e instanceof TypeError ? "Impossible de joindre le serveur. Aucune suppression n'est confirmée : actualisez la liste avant de réessayer." : e.message; }
  async function lire(url, options = {}) {
    const r = await fetch(url, {credentials: "same-origin", cache: "no-store", ...options});
    if (r.redirected || r.status === 401) throw new Error("Session expirée. Reconnectez-vous.");
    if (r.status === 204) return null;
    const contenu = (r.headers.get("content-type") || "").includes("application/json") ? await r.json() : null;
    if (!r.ok) throw new Error(contenu?.message || "Opération refusée (HTTP " + r.status + ").");
    if (!contenu) throw new Error("Réponse du serveur inattendue.");
    return contenu;
  }
  function champs(disabled) { confirmation.disabled = disabled; accepter.disabled = disabled; confirmer.disabled = disabled; }
  async function ouvrir(id, callback) {
    if (enCours) return;
    const numero = ++generation;
    apercu = null; apresSuppression = callback; formulaire.reset(); confirmation.setCustomValidity("");
    erreur.classList.add("d-none"); $("suppressionProjetDetails").classList.add("d-none");
    $("suppressionProjetChargement").classList.remove("d-none"); champs(true); modal.show();
    try {
      const donnees = await lire("/api/projets/" + encodeURIComponent(id) + "/suppression");
      if (numero !== generation) return;
      apercu = donnees;
      $("suppressionProjetNom").textContent = donnees.titre;
      $("suppressionProjetCode").textContent = donnees.codeProjet;
      for (const [champ, cle] of [["suppressionNombreCommentaires", "nombreCommentaires"], ["suppressionNombreEquipes", "nombreEquipes"], ["suppressionNombreAppartenances", "nombreAppartenances"], ["suppressionNombreTaches", "nombreTaches"], ["suppressionNombreAffectations", "nombreAffectations"], ["suppressionNombreFeuilles", "nombreFeuilles"], ["suppressionNombreSaisies", "nombreSaisies"]]) $(champ).textContent = donnees[cle];
      $("suppressionNombreHeures").textContent = Number(donnees.heuresNonApprouvees).toLocaleString("fr-CA", {maximumFractionDigits: 2});
      if (donnees.possible) { $("suppressionProjetDetails").classList.remove("d-none"); champs(false); }
      else afficherErreur(donnees.motifRefus || "Ce projet ne peut pas être supprimé.");
    } catch(e) { if (numero === generation) afficherErreur(texteErreur(e)); }
    finally { if (numero === generation) $("suppressionProjetChargement").classList.add("d-none"); }
  }
  confirmation.addEventListener("input", () => confirmation.setCustomValidity(""));
  formulaire.addEventListener("submit", async e => {
    e.preventDefault(); if (enCours || !apercu?.possible) return;
    confirmation.setCustomValidity(confirmation.value.trim() === apercu.codeProjet ? "" : "Recopiez exactement le code du projet.");
    if (!formulaire.reportValidity()) return;
    const courant = apercu, callback = apresSuppression;
    enCours = true; erreur.classList.add("d-none");
    element.querySelectorAll("button,input").forEach(b => b.disabled = true);
    confirmer.textContent = "Suppression…";
    try {
      const csrf = await lire("/api/csrf");
      if (!csrf.headerName || !csrf.token) throw new Error("Jeton de sécurité indisponible. Rechargez la page.");
      await lire("/api/projets/" + encodeURIComponent(courant.idProjet), {
        method: "DELETE", headers: {"Content-Type": "application/json", Accept: "application/json", [csrf.headerName]: csrf.token},
        body: JSON.stringify({confirmationCode: confirmation.value.trim(), empreinte: courant.empreinte})
      });
      enCours = false; modal.hide();
      if (callback) callback(courant.idProjet);
    } catch(e) { afficherErreur(texteErreur(e)); }
    finally {
      enCours = false; confirmer.textContent = "Supprimer définitivement";
      element.querySelectorAll("button,input").forEach(b => b.disabled = false);
      if (!apercu?.possible) champs(true);
    }
  });
  element.addEventListener("hidden.bs.modal", () => { generation++; apercu = null; apresSuppression = null; formulaire.reset(); confirmation.setCustomValidity(""); });
  window.LagSuppressionProjet = Object.freeze({ouvrir});
})();
