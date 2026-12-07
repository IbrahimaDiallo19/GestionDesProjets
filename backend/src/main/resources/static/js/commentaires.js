(() => {
  "use strict";
  const element = (tag, classe, texte) => {
    const e = document.createElement(tag);
    if (classe) e.className = classe;
    if (texte !== undefined) e.textContent = texte;
    return e;
  };
  const date = (s) =>
    new Intl.DateTimeFormat("fr-CA", {
      dateStyle: "medium",
      timeStyle: "short",
    }).format(new Date(s));
  async function api(url, options = {}) {
    const r = await fetch(url, {
      credentials: "same-origin",
      cache: "no-store",
      ...options,
    });
    if (r.redirected || r.status === 401)
      throw Error("Session expirée. Reconnectez-vous.");
    if (r.status === 204) return null;
    const d = (r.headers.get("content-type") || "").includes("application/json")
      ? await r.json()
      : null;
    if (!r.ok)
      throw Error(d?.message || "Opération refusée (HTTP " + r.status + ").");
    if (d === null) throw Error("Réponse du serveur inattendue.");
    return d;
  }
  function afficher(hote, idTache) {
    const bloc = element("section", "border-top mt-4 pt-3");
    hote.append(bloc);
    const tete = element(
      "div",
      "d-flex justify-content-between align-items-center gap-2 mb-2",
    );
    tete.append(element("h3", "h5 mb-0", "Commentaires"));
    const actualiser = element(
      "button",
      "btn btn-sm btn-outline-lag",
      "Actualiser",
    );
    actualiser.type = "button";
    tete.append(actualiser);
    bloc.append(tete);
    bloc.append(
      element(
        "p",
        "small text-muted",
        "Ces échanges sont distincts des notes de saisie du temps. Modification ou suppression par l’auteur pendant 20 minutes, avant toute réponse.",
      ),
    );
    const erreur = element("div", "alert alert-danger d-none");
    erreur.setAttribute("role", "alert");
    bloc.append(erreur);
    const resultat = element("div", "small text-success mb-2");
    resultat.setAttribute("role", "status");
    bloc.append(resultat);
    const liste = element("div", "mb-3");
    bloc.append(liste);
    const formulaire = element("form");
    const contexte = element("p", "small fw-semibold mb-2");
    contexte.setAttribute("aria-live", "polite");
    const label = element("label", "form-label d-block", "Votre commentaire");
    const champ = element("textarea", "form-control mb-2");
    champ.required = true;
    champ.maxLength = 4000;
    champ.rows = 3;
    champ.setAttribute("aria-label", "Votre commentaire");
    label.append(champ);
    const envoyer = element("button", "btn btn-primary btn-sm", "Publier");
    envoyer.type = "submit";
    const annuler = element(
      "button",
      "btn btn-outline-lag btn-sm ms-2",
      "Annuler",
    );
    annuler.type = "button";
    formulaire.append(contexte, label, envoyer, annuler);
    bloc.append(formulaire);
    let fil = null,
      mode = null,
      parent = null,
      occupe = false,
      version = 0;
    const url = "/api/commentaires/taches/" + idTache;
    const visible = () => bloc.isConnected;
    function controls() {
      bloc
        .querySelectorAll("button,textarea")
        .forEach((e) => (e.disabled = occupe));
      formulaire.classList.toggle("d-none", !fil?.peutCommenter);
    }
    function reset() {
      mode = null;
      parent = null;
      champ.value = "";
      contexte.textContent = "Nouveau commentaire";
      envoyer.textContent = "Publier";
    }
    function signaler(e) {
      erreur.textContent =
        e instanceof TypeError
          ? "Impossible de joindre le serveur."
          : e.message;
      erreur.classList.remove("d-none");
    }
    function button(texte, fn) {
      const b = element(
        "button",
        "btn btn-sm btn-outline-lag me-2 mt-2",
        texte,
      );
      b.type = "button";
      b.addEventListener("click", fn);
      return b;
    }
    function rendu() {
      liste.replaceChildren();
      const niveaux = new Map();
      for (const c of fil.commentaires) {
        const niveau = c.idParent ? (niveaux.get(c.idParent) ?? 0) + 1 : 0;
        niveaux.set(c.idCommentaire, niveau);
        const article = element("article", "border rounded p-3 mb-2");
        article.style.marginLeft = Math.min(niveau, 5) * 12 + "px";
        article.append(
          element("strong", "d-block", c.prenomAuteur + " " + c.nomAuteur),
        );
        const meta =
          date(c.datePublication) +
          (c.dateModification
            ? " — Modifié le " + date(c.dateModification)
            : "") +
          (c.idParent ? " — Réponse au message #" + c.idParent : "");
        article.append(
          element(
            "small",
            "text-muted d-block mb-2",
            "#" + c.idCommentaire + " — " + meta,
          ),
        );
        const contenu = element("p", "mb-0", c.contenu);
        contenu.style.whiteSpace = "pre-wrap";
        contenu.style.overflowWrap = "anywhere";
        article.append(contenu);
        if (fil.peutCommenter)
          article.append(
            button("Répondre", () => {
              reset();
              parent = c.idCommentaire;
              contexte.textContent =
                "Réponse à " +
                c.prenomAuteur +
                " " +
                c.nomAuteur +
                " (#" +
                c.idCommentaire +
                ")";
              champ.focus();
            }),
          );
        // L'heure locale ne remplace jamais le contrôle final effectué par le serveur.
        if (
          fil.peutCommenter &&
          c.modifiable &&
          Date.now() < Date.parse(c.limiteModification)
        ) {
          article.append(
            button("Modifier", () => {
              reset();
              mode = c.idCommentaire;
              champ.value = c.contenu;
              contexte.textContent = "Modification du message #" + mode;
              envoyer.textContent = "Enregistrer";
              champ.focus();
            }),
          );
          article.append(
            button("Supprimer", () => {
              if (window.confirm("Supprimer votre commentaire ?"))
                mutation(
                  "DELETE",
                  url + "/" + c.idCommentaire,
                  undefined,
                  "Commentaire supprimé.",
                );
            }),
          );
        }
        liste.append(article);
      }
      if (!fil.commentaires.length)
        liste.append(
          element("p", "text-muted", "Aucun commentaire pour cette tâche."),
        );
      if (!fil.peutCommenter)
        liste.append(
          element(
            "p",
            "small text-muted",
            "Lecture seule : vous pouvez consulter les échanges de ce projet.",
          ),
        );
      controls();
    }
    async function charger() {
      const numero = ++version;
      const d = await api(url);
      if (!visible() || numero !== version) return;
      fil = d;
      rendu();
    }
    async function mutation(method, endpoint, body, texte) {
      if (occupe || !fil?.peutCommenter) return;
      occupe = true;
      controls();
      erreur.classList.add("d-none");
      resultat.textContent = "";
      try {
        const csrf = await api("/api/csrf");
        if (!visible()) return;
        if (!csrf.headerName || !csrf.token)
          throw Error("Jeton de sécurité indisponible.");
        await api(endpoint, {
          method,
          headers: {
            "Content-Type": "application/json",
            [csrf.headerName]: csrf.token,
          },
          ...(body === undefined ? {} : { body: JSON.stringify(body) }),
        });
        if (!visible()) return;
        reset();
        resultat.textContent = texte;
        try {
          await charger();
        } catch (e) {
          signaler(
            Error(
              "Action enregistrée, mais actualisation impossible. " + e.message,
            ),
          );
        }
      } catch (e) {
        if (visible()) signaler(e);
      } finally {
        occupe = false;
        if (visible()) controls();
      }
    }
    actualiser.addEventListener("click", async () => {
      if (occupe) return;
      occupe = true;
      controls();
      erreur.classList.add("d-none");
      try {
        await charger();
      } catch (e) {
        signaler(e);
      } finally {
        occupe = false;
        if (visible()) controls();
      }
    });
    annuler.addEventListener("click", reset);
    formulaire.addEventListener("submit", (e) => {
      e.preventDefault();
      if (!formulaire.reportValidity()) return;
      if (!champ.value.trim()) {
        signaler(Error("Le commentaire ne peut pas être vide."));
        return;
      }
      mutation(
        mode ? "PUT" : "POST",
        mode ? url + "/" + mode : url,
        mode
          ? { contenu: champ.value.trim() }
          : { contenu: champ.value.trim(), idParent: parent },
        mode ? "Commentaire modifié." : "Commentaire publié.",
      );
    });
    reset();
    formulaire.classList.add("d-none");
    liste.textContent = "Chargement des commentaires…";
    charger().catch((e) => {
      if (visible()) {
        liste.textContent = "Commentaires indisponibles.";
        signaler(e);
      }
    });
  }
  function ouvrir(id, nom) {
    let modal = document.getElementById("discussionTacheModal");
    if (!modal) {
      modal = element("div", "modal fade");
      modal.id = "discussionTacheModal";
      modal.tabIndex = -1;
      modal.setAttribute("aria-labelledby", "discussionTacheTitre");
      const dialogue = element(
          "div",
          "modal-dialog modal-lg modal-dialog-centered modal-dialog-scrollable",
        ),
        contenu = element("div", "modal-content"),
        header = element("div", "modal-header");
      const titre = element("h2", "modal-title h5");
      titre.id = "discussionTacheTitre";
      const fermer = element("button", "btn-close");
      fermer.type = "button";
      fermer.dataset.bsDismiss = "modal";
      fermer.setAttribute("aria-label", "Fermer");
      header.append(titre, fermer);
      const corps = element("div", "modal-body");
      corps.id = "discussionTacheCorps";
      contenu.append(header, corps);
      dialogue.append(contenu);
      modal.append(dialogue);
      document.body.append(modal);
      modal.addEventListener("hidden.bs.modal", () =>
        document.getElementById("discussionTacheCorps").replaceChildren(),
      );
    }
    document.getElementById("discussionTacheTitre").textContent =
      nom || "Discussion de la tâche";
    const corps = document.getElementById("discussionTacheCorps");
    corps.replaceChildren();
    afficher(corps, id);
    bootstrap.Modal.getOrCreateInstance(modal).show();
  }
  window.CommentairesTache = { afficher, ouvrir };
})();
