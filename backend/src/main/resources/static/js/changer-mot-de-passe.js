(() => {
  "use strict";
  const form = document.getElementById("motDePasseForm");
  const erreur = document.getElementById("motDePasseErreur");
  const enregistrer = document.getElementById("enregistrerMotDePasse");
  const quitter = document.getElementById("quitterMotDePasse");
  function afficher(e) { erreur.textContent = e.message; erreur.classList.remove("d-none"); }
  async function csrf() {
    const r = await fetch("/api/csrf", {credentials:"same-origin", cache:"no-store"});
    if (!r.ok) throw new Error("Rechargez la page puis réessayez.");
    const c = await r.json();
    if (!c.headerName || !c.token) throw new Error("Jeton de sécurité indisponible.");
    return c;
  }
  form.addEventListener("submit", async e => {
    e.preventDefault(); if (enregistrer.disabled || !form.reportValidity()) return;
    const nouveau = document.getElementById("nouveauMotDePasse").value;
    const confirmation = document.getElementById("confirmation").value;
    erreur.classList.add("d-none");
    if (nouveau !== confirmation) { afficher(new Error("Les deux mots de passe ne correspondent pas.")); return; }
    if (new TextEncoder().encode(nouveau).length > 72) { afficher(new Error("Le mot de passe dépasse 72 octets. Réduisez sa longueur.")); return; }
    enregistrer.disabled = true; quitter.disabled = true;
    try {
      const c = await csrf();
      const r = await fetch("/api/mot-de-passe", { method:"POST", credentials:"same-origin", cache:"no-store",
        headers:{"Content-Type":"application/json", Accept:"application/json",[c.headerName]:c.token},
        body:JSON.stringify({nouveauMotDePasse:nouveau, confirmation}) });
      if (r.redirected || r.status === 401) throw new Error("Votre accès a expiré ou a été remplacé. Demandez de nouveaux accès à votre administrateur.");
      const resultat = await r.json();
      if (!r.ok) throw new Error(resultat.message || "Changement refusé.");
      form.reset(); window.location.assign(resultat.destination);
    } catch(e) { afficher(e instanceof TypeError ? new Error("Impossible de joindre le serveur.") : e); }
    finally { enregistrer.disabled=false; quitter.disabled=false; }
  });
  quitter.addEventListener("click", async () => {
    quitter.disabled=true;
    try {
      const c=await csrf();
      const r=await fetch("/logout",{method:"POST",credentials:"same-origin",headers:{[c.headerName]:c.token}});
      if (!r.ok) throw new Error("Déconnexion impossible. Réessayez.");
      window.location.assign("/index.html");
    } catch(e) { afficher(e); quitter.disabled=false; }
  });
})();
