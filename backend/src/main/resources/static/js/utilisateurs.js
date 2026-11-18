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
    td.colSpan = 4;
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

      corps.appendChild(ligne);
    });
  }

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

  recherche.addEventListener("input", afficher);
  filtreRole.addEventListener("change", afficher);
  filtreStatut.addEventListener("change", afficher);

  formulaire.addEventListener("submit", async (event) => {
    event.preventDefault();

    if (bouton.disabled) return;

    bouton.disabled = true;
    bouton.textContent = "Enregistrement…";
    erreurCreation.classList.add("d-none");

    try {
      const donnees = {
        prenom: document.getElementById("uFirst").value.trim(),
        nom: document.getElementById("uLast").value.trim(),
        courriel: document.getElementById("uEmail").value.trim(),
        motDePasse: document.getElementById("uPassword").value,
        codeRole: document.getElementById("uRole").value,
        estActif:
          document.getElementById("uStatus").value === "true"
      };

      const csrf = await lireJson("/api/csrf");

      if (!csrf.headerName || !csrf.token) {
        throw new Error(
          "Jeton de sécurité indisponible. Recharge la page."
        );
      }

      await lireJson("/api/utilisateurs", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Accept: "application/json",
          [csrf.headerName]: csrf.token
        },
        body: JSON.stringify(donnees)
      });

      formulaire.reset();

      if (window.bootstrap) {
        bootstrap.Modal.getOrCreateInstance(
          document.getElementById("userModal")
        ).hide();

        const toast = document.getElementById("appToast");

        toast.querySelector(".toast-body").textContent =
          "Compte créé pour " +
          donnees.prenom + " " + donnees.nom + ".";

        bootstrap.Toast.getOrCreateInstance(toast).show();
      }

      await charger();

    } catch (erreur) {
      erreurCreation.textContent = erreur instanceof TypeError
        ? "Impossible de joindre Spring Boot."
        : erreur.message;

      erreurCreation.classList.remove("d-none");

    } finally {
      bouton.disabled = false;
      bouton.textContent = "Créer l'utilisateur";
    }
  });

  charger();
})();