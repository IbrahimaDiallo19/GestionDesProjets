(() => {
  "use strict";

  const corps = document.getElementById("listeUtilisateurs");
  const recherche = document.getElementById("rechercheUtilisateurs");
  const filtreRole = document.getElementById("filtreRole");
  const filtreStatut = document.getElementById("filtreStatut");
  const compteur = document.getElementById("nombreUtilisateurs");
  const compteurMenu = document.getElementById("compteurMenu");
  const resume = document.getElementById("resumeUtilisateurs");
  const erreurListe = document.getElementById("erreurListe");
  const formulaire = document.getElementById("userForm");
  const bouton = document.getElementById("createUserButton");
  const erreurCreation = document.getElementById("userError");

  const roles = {
    ADMIN: ["Administrateur", "badge-administrateur"],
    GESTIONNAIRE: ["Gestionnaire", "badge-gestionnaire"],
    EMPLOYE: ["Employé", "badge-employe"]
  };

  let utilisateurs = [];
  let idEdition = null;
  let statutEnCours = false;
  const modalElement = document.getElementById("userModal");
  const noticeAcces = document.getElementById("noticeAcces");
  const champStatut = document.getElementById("uStatus");

  function preparerCreation() {
    idEdition = null;
    formulaire.reset();
    erreurCreation.classList.add("d-none");
    document.getElementById("userModalTitle").textContent = "Nouvel utilisateur";
    bouton.textContent = "Créer l'utilisateur";
    noticeAcces.classList.remove("d-none");
    champStatut.disabled = false;
    champStatut.closest(".col-6").classList.remove("d-none");
  }

  modalElement.addEventListener("show.bs.modal", event => {
    if (event.relatedTarget && !bouton.disabled) preparerCreation();
  });
  modalElement.addEventListener("hidden.bs.modal", preparerCreation);

  corps.addEventListener("click", event => {
    const action = event.target.closest("button[data-modifier]");
    if (!action || bouton.disabled || statutEnCours) return;
    const utilisateur = utilisateurs.find(u => u.idUtilisateur === Number(action.dataset.modifier));
    if (!utilisateur) return;
    preparerCreation();
    idEdition = utilisateur.idUtilisateur;
    document.getElementById("userModalTitle").textContent = "Modifier l'utilisateur";
    bouton.textContent = "Enregistrer les modifications";
    document.getElementById("uFirst").value = utilisateur.prenom;
    document.getElementById("uLast").value = utilisateur.nom;
    document.getElementById("uEmail").value = utilisateur.courriel;
    document.getElementById("uRole").value = utilisateur.codeRole;
    noticeAcces.classList.add("d-none");
    champStatut.disabled = true;
    champStatut.closest(".col-6").classList.add("d-none");
    bootstrap.Modal.getOrCreateInstance(modalElement).show();
  });

  function normaliser(texte) {
    return String(texte ?? "")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLowerCase()
      .trim();
  }

  function cellule(ligne, texte) {
    const td = document.createElement("td");
    td.textContent = texte;
    ligne.appendChild(td);
    return td;
  }

  function ligneMessage(texte) {
    const ligne = document.createElement("tr");
    const td = cellule(ligne, texte);
    td.colSpan = 5;
    td.className = "text-center text-muted py-4";
    corps.replaceChildren(ligne);
  }

  async function lireJson(url, options = {}) {
    const reponse = await fetch(url, {
      credentials: "same-origin",
      cache: "no-store",
      ...options
    });

    if (reponse.redirected || reponse.status === 401) {
      throw new Error(
        "Session expirée. Reconnecte-toi comme administrateur."
      );
    }

    if (reponse.status === 403) {
      throw new Error(
        "Accès refusé. Reconnecte-toi comme administrateur."
      );
    }

    if (reponse.status === 204) return null;
    const resultat = await reponse.json().catch(() => null);

    if (!reponse.ok) {
      throw new Error(
        resultat?.message || "Erreur HTTP " + reponse.status + "."
      );
    }

    if (resultat === null) {
      throw new Error(
        "Le serveur n'a pas renvoyé de données JSON."
      );
    }

    return resultat;
  }

  function afficher() {
    const q = normaliser(recherche.value);

    const visibles = utilisateurs.filter((u) =>
      normaliser(
        u.prenom + " " + u.nom + " " + u.courriel
      ).includes(q)
      && (!filtreRole.value || u.codeRole === filtreRole.value)
      && (
        !filtreStatut.value
        || String(u.estActif) === filtreStatut.value
      )
    );

    corps.replaceChildren();

    compteur.textContent =
      visibles.length + " utilisateur" +
      (visibles.length > 1 ? "s" : "");

    compteurMenu.textContent = utilisateurs.length;

    resume.textContent =
      visibles.length + " affiché(s) sur " +
      utilisateurs.length + " compte(s).";

    if (!visibles.length) {
      ligneMessage(
        utilisateurs.length
          ? "Aucun utilisateur ne correspond aux filtres."
          : "Aucun utilisateur enregistré."
      );
      return;
    }

    visibles.forEach((u) => {
      const ligne = document.createElement("tr");

      if (!u.estActif) ligne.classList.add("row-disabled");

      const nomCellule = document.createElement("td");
      const bloc = document.createElement("div");
      bloc.className = "d-flex align-items-center gap-2";

      const avatar = document.createElement("span");
      avatar.className = "avatar avatar-sm avatar-0";
      avatar.textContent = (
        String(u.prenom ?? "").charAt(0) +
        String(u.nom ?? "").charAt(0)
      ).toUpperCase();

      const nom = document.createElement("span");
      nom.className = "cell-title";
      nom.textContent = (u.prenom + " " + u.nom).trim();

      bloc.append(avatar, nom);
      nomCellule.appendChild(bloc);
      ligne.appendChild(nomCellule);

      cellule(ligne, u.courriel);

      const role = roles[u.codeRole] || [
        u.codeRole, "bg-secondary"
      ];

      const badgeRole = document.createElement("span");
      badgeRole.className = "badge " + role[1];
      badgeRole.textContent = role[0];

      const roleCellule = document.createElement("td");
      roleCellule.appendChild(badgeRole);
      ligne.appendChild(roleCellule);

      const badgeStatut = document.createElement("span");
      badgeStatut.className = u.estActif
        ? "badge badge-actif"
        : "badge badge-desactive";
      badgeStatut.textContent = u.estActif
        ? "Actif"
        : "Désactivé";

      const statutCellule = document.createElement("td");
      statutCellule.appendChild(badgeStatut);
      ligne.appendChild(statutCellule);

      const actions = document.createElement("td");
      actions.className = "text-end";
      actions.style.opacity = "1";
      const modifier = document.createElement("button");
      modifier.type = "button";
      modifier.className = "btn btn-sm btn-outline-lag";
      modifier.dataset.modifier = String(u.idUtilisateur);
      modifier.textContent = "Modifier";
      modifier.setAttribute("aria-label", "Modifier le compte de " + u.prenom + " " + u.nom);
      modifier.disabled = statutEnCours;
      const statutButton = document.createElement("button");
      statutButton.type = "button";
      statutButton.className = "btn btn-sm ms-2 " + (u.estActif ? "btn-outline-danger" : "btn-outline-lag");
      statutButton.dataset.statut = String(u.idUtilisateur);
      statutButton.textContent = u.estActif ? "Désactiver" : "Activer";
      statutButton.disabled = statutEnCours;
      statutButton.setAttribute("aria-label", statutButton.textContent + " le compte de " + u.prenom + " " + u.nom);
      const supprimer = document.createElement("button");
      supprimer.type = "button";
      supprimer.className = "btn btn-sm btn-outline-danger ms-2";
      supprimer.dataset.supprimer = String(u.idUtilisateur);
      supprimer.textContent = "Supprimer";
      supprimer.disabled = statutEnCours;
      supprimer.setAttribute("aria-label", "Supprimer le compte de " + u.prenom + " " + u.nom);
      actions.append(modifier, statutButton, supprimer);
      {
        const acces = document.createElement("button");
        acces.type = "button"; acces.className = "btn btn-sm btn-outline-lag ms-2";
        acces.dataset.acces = String(u.idUtilisateur); acces.textContent = u.changementMotDePasseRequis ? "Renvoyer les accès" : "Réinitialiser les accès";
        acces.disabled = statutEnCours || !u.estActif;
        actions.appendChild(acces);
        const etat = document.createElement("div");
        etat.className = "small text-muted mt-1";
        etat.textContent = ({ENVOYE:"Courriel envoyé · mot de passe à modifier", ECHEC:"Échec d'envoi · accès à renvoyer",
          ENVOI_EN_COURS:"Envoi en cours", A_RENOUVELER:"Courriel modifié · accès à renouveler"})[u.statutCourriel] || "Mot de passe à modifier";
        if (u.changementMotDePasseRequis) actions.appendChild(etat);
      }

      ligne.appendChild(actions);
      corps.appendChild(ligne);
    });
  }

  corps.addEventListener("click", async event => {
    const action = event.target.closest("button[data-acces]");
    if (!action || action.disabled || statutEnCours || bouton.disabled) return;
    const u = utilisateurs.find(v => v.idUtilisateur === Number(action.dataset.acces));
    if (!u) return;
    const confirmationCourriel = window.prompt("Réinitialiser le mot de passe de " + u.prenom + " " + u.nom
      + " ? Son mot de passe actuel et toutes ses sessions seront invalidés. Recopiez le courriel pour confirmer : " + u.courriel);
    if (confirmationCourriel === null) return;
    if (confirmationCourriel.trim().toLowerCase() !== u.courriel.toLowerCase()) {
      window.alert("Le courriel ne correspond pas. Aucune modification effectuée."); return;
    }
    statutEnCours = true; afficher();
    try {
      const csrf = await lireJson("/api/csrf");
      const resultat = await lireJson("/api/utilisateurs/" + u.idUtilisateur + "/acces-provisoires", {
        method: "POST", headers: { "Content-Type": "application/json", Accept: "application/json", [csrf.headerName]: csrf.token },
        body: JSON.stringify({confirmationCourriel})
      });
      window.alert(resultat.message);
      const moi = await fetch("/api/moi", {credentials: "same-origin", cache: "no-store"});
      if (moi.redirected || moi.status === 401) { window.location.assign("/index.html"); return; }
      await charger();
    } catch (e) { erreurListe.textContent = e.message; erreurListe.classList.remove("d-none"); }
    finally { statutEnCours = false; afficher(); }
  });

  async function charger() {
    erreurListe.classList.add("d-none");

    try {
      const resultat = await lireJson("/api/utilisateurs", {
        headers: { Accept: "application/json" }
      });

      if (!Array.isArray(resultat)) {
        throw new Error(
          "La réponse doit être une liste d'utilisateurs."
        );
      }

      utilisateurs = resultat.sort(
        (a, b) => b.idUtilisateur - a.idUtilisateur
      );

      afficher();

    } catch (erreur) {
      erreurListe.textContent = erreur instanceof TypeError
        ? "Impossible de joindre Spring Boot."
        : erreur.message;

      erreurListe.classList.remove("d-none");
      compteur.textContent = "Indisponible";
      compteurMenu.textContent = "—";
      resume.textContent = "Chargement impossible.";

      ligneMessage("La liste n'a pas pu être chargée.");
    }
  }

  corps.addEventListener("click", async event => {
    const action = event.target.closest("button[data-statut]");
    if (!action || statutEnCours || bouton.disabled) return;
    const utilisateur = utilisateurs.find(u => u.idUtilisateur === Number(action.dataset.statut));
    if (!utilisateur) return;
    const nouveauStatut = !utilisateur.estActif;
    const confirme = window.confirm(
      (nouveauStatut ? "Activer" : "Désactiver") + " le compte de " + utilisateur.prenom + " " + utilisateur.nom +
      " (" + utilisateur.courriel + ") ?\n\n" +
      (nouveauStatut ? "La personne pourra de nouveau se connecter avec son compte." :
        "Les nouvelles connexions seront refusées et les sessions existantes seront bloquées à leur prochaine requête protégée. Les données seront conservées.")
    );
    if (!confirme) return;
    statutEnCours = true;
    bouton.disabled = true;
    erreurListe.classList.add("d-none");
    afficher();
    try {
      const csrf = await lireJson("/api/csrf");
      if (!csrf.headerName || !csrf.token) throw new Error("Jeton de sécurité indisponible. Rechargez la page.");
      const resultat = await lireJson("/api/utilisateurs/" + utilisateur.idUtilisateur + "/statut", {
        method: "PATCH",
        headers: { "Content-Type": "application/json", Accept: "application/json", [csrf.headerName]: csrf.token },
        body: JSON.stringify({ estActif: nouveauStatut, statutActuel: utilisateur.estActif })
      });
      Object.assign(utilisateur, resultat);
      const toast = document.getElementById("appToast");
      toast.querySelector(".toast-body").textContent = "Compte " + (nouveauStatut ? "activé" : "désactivé") + " pour " + utilisateur.prenom + " " + utilisateur.nom + ".";
      bootstrap.Toast.getOrCreateInstance(toast).show();
    } catch (erreur) {
      erreurListe.textContent = erreur instanceof TypeError ? "Impossible de joindre le serveur. Actualisez la liste pour vérifier le statut enregistré." : erreur.message;
      erreurListe.classList.remove("d-none");
    } finally {
      statutEnCours = false;
      bouton.disabled = false;
      afficher();
    }
  });

  corps.addEventListener("click", async event => {
    const action = event.target.closest("button[data-supprimer]");
    if (!action || statutEnCours || bouton.disabled) return;
    const utilisateur = utilisateurs.find(u => u.idUtilisateur === Number(action.dataset.supprimer));
    if (!utilisateur) return;
    const confirmation = window.prompt(
      "Supprimer définitivement le compte de " + utilisateur.prenom + " " + utilisateur.nom + " ?\n\n" +
      "La suppression est possible uniquement sans données liées. Pour conserver le compte et son historique, choisissez plutôt Désactiver.\n\n" +
      "Recopiez son courriel pour confirmer : " + utilisateur.courriel
    );
    if (confirmation === null) return;
    erreurListe.classList.add("d-none");
    if (confirmation.trim().toLowerCase() !== utilisateur.courriel.toLowerCase()) {
      erreurListe.textContent = "Suppression annulée : le courriel de confirmation ne correspond pas.";
      erreurListe.classList.remove("d-none");
      return;
    }
    statutEnCours = true;
    bouton.disabled = true;
    afficher();
    try {
      const csrf = await lireJson("/api/csrf");
      if (!csrf.headerName || !csrf.token) throw new Error("Jeton de sécurité indisponible. Rechargez la page.");
      await lireJson("/api/utilisateurs/" + utilisateur.idUtilisateur, {
        method: "DELETE",
        headers: { "Content-Type": "application/json", Accept: "application/json", [csrf.headerName]: csrf.token },
        body: JSON.stringify({ confirmationCourriel: confirmation.trim() })
      });
      utilisateurs = utilisateurs.filter(u => u.idUtilisateur !== utilisateur.idUtilisateur);
      const toast = document.getElementById("appToast");
      toast.querySelector(".toast-body").textContent = "Compte supprimé pour " + utilisateur.prenom + " " + utilisateur.nom + ".";
      bootstrap.Toast.getOrCreateInstance(toast).show();
    } catch (erreur) {
      erreurListe.textContent = erreur instanceof TypeError ? "Impossible de joindre le serveur. Rechargez la liste pour vérifier si la suppression a été enregistrée." : erreur.message;
      erreurListe.classList.remove("d-none");
    } finally {
      statutEnCours = false;
      bouton.disabled = false;
      afficher();
    }
  });

  recherche.addEventListener("input", afficher);
  filtreRole.addEventListener("change", afficher);
  filtreStatut.addEventListener("change", afficher);

  formulaire.addEventListener("submit", async (event) => {
    event.preventDefault();

    if (bouton.disabled || !formulaire.reportValidity()) return;
    const edition = idEdition;
    const champs = [...formulaire.querySelectorAll("input,select")];
    const etats = champs.map(c => c.disabled);
    bouton.disabled = true;
    bouton.textContent = "Enregistrement…";
    erreurCreation.classList.add("d-none");

    try {
      const donnees = {
        prenom: document.getElementById("uFirst").value.trim(),
        nom: document.getElementById("uLast").value.trim(),
        courriel: document.getElementById("uEmail").value.trim(),
        codeRole: document.getElementById("uRole").value,
        estActif:
          document.getElementById("uStatus").value === "true"
      };

      if (edition !== null) {
        delete donnees.estActif;
      }
      champs.forEach(c => { c.disabled = true; });
      const csrf = await lireJson("/api/csrf");

      if (!csrf.headerName || !csrf.token) {
        throw new Error(
          "Jeton de sécurité indisponible. Recharge la page."
        );
      }

      const resultatCreation = await lireJson(edition === null ? "/api/utilisateurs" : "/api/utilisateurs/" + edition, {
        method: edition === null ? "POST" : "PUT",
        headers: {
          "Content-Type": "application/json",
          Accept: "application/json",
          [csrf.headerName]: csrf.token
        },
        body: JSON.stringify(donnees)
      });

      // Un changement du courriel ou du rôle invalide les anciennes sessions.
      if (edition !== null) {
        const profil = await fetch("/api/moi", { credentials: "same-origin", cache: "no-store" });
        if (profil.redirected || profil.status === 401 || profil.status === 403) {
          window.alert("Compte modifié. Reconnectez-vous avec vos nouveaux identifiants et dans le bon espace.");
          window.location.assign("/index.html");
          return;
        }
        if (profil.ok) {
          const moi = await profil.json();
          if (document.getElementById("profilNom")) document.getElementById("profilNom").textContent = moi.prenom + " " + moi.nom;
          if (document.getElementById("profilInitiales")) document.getElementById("profilInitiales").textContent = (moi.prenom.charAt(0) + moi.nom.charAt(0)).toUpperCase();
        }
      }
      formulaire.reset();

      if (window.bootstrap) {
        bootstrap.Modal.getOrCreateInstance(
          document.getElementById("userModal")
        ).hide();

        const toast = document.getElementById("appToast");

        toast.querySelector(".toast-body").textContent =
          (edition === null ? "Compte créé pour " : "Compte modifié pour ") +
          donnees.prenom + " " + donnees.nom + ".";

        bootstrap.Toast.getOrCreateInstance(toast).show();
      }

      await charger();
      if (edition === null) {
        window.alert(resultatCreation.message);
      }

    } catch (erreur) {
      erreurCreation.textContent = erreur instanceof TypeError
        ? "Impossible de joindre Spring Boot."
        : erreur.message;

      erreurCreation.classList.remove("d-none");

    } finally {
      champs.forEach((c, i) => { c.disabled = etats[i]; });
      bouton.disabled = false;
      bouton.textContent = idEdition === null ? "Créer l'utilisateur" : "Enregistrer les modifications";
    }
  });

  charger();
})();