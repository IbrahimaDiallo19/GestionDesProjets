(() => {
  "use strict";

  const roles = {
    ADMIN: {
      nom: "Administrateur",
      classe: "badge-administrateur"
    },
    GESTIONNAIRE: {
      nom: "Gestionnaire",
      classe: "badge-gestionnaire"
    },
    EMPLOYE: {
      nom: "Employé",
      classe: "badge-employe"
    }
  };

  let utilisateurs = [];

  const erreurListe = document.getElementById("adminError");
  const recherche = document.getElementById("rolesSearch");
  const boutonActualiser = document.getElementById("adminRefresh");

  function texte(id, valeur) {
    const element = document.getElementById(id);

    if (element) {
      element.textContent = String(valeur);
    }
  }

  function normaliser(valeur) {
    return String(valeur ?? "")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLowerCase()
      .trim();
  }

  function estActif(utilisateur) {
    return utilisateur.estActif === true ||
      utilisateur.estActif === 1 ||
      utilisateur.estActif === "true";
  }

  function nomComplet(utilisateur) {
    return [
      utilisateur.prenom,
      utilisateur.nom
    ].filter(Boolean).join(" ");
  }

  function creerBadge(libelle, classe) {
    const badge = document.createElement("span");
    badge.className = "badge " + classe;
    badge.textContent = libelle;

    return badge;
  }

  function creerIdentite(utilisateur) {
    const bloc = document.createElement("div");
    bloc.className = "d-flex align-items-center gap-2";

    const avatar = document.createElement("span");
    avatar.className = "avatar avatar-sm avatar-0";

    avatar.textContent = (
      String(utilisateur.prenom ?? "").trim().slice(0, 1) +
      String(utilisateur.nom ?? "").trim().slice(0, 1)
    ).toUpperCase() || "?";

    const informations = document.createElement("div");

    const nom = document.createElement("strong");
    nom.className = "d-block small";
    nom.textContent = nomComplet(utilisateur);

    const courriel = document.createElement("small");
    courriel.className = "text-muted";
    courriel.textContent = utilisateur.courriel ?? "";

    informations.append(nom, courriel);
    bloc.append(avatar, informations);

    return bloc;
  }

  function afficherLigneMessage(tbody, message) {
    if (!tbody) return;

    const ligne = document.createElement("tr");
    const cellule = document.createElement("td");

    cellule.colSpan = 3;
    cellule.className = "text-center text-muted py-4";
    cellule.textContent = message;

    ligne.appendChild(cellule);
    tbody.replaceChildren(ligne);
  }

  function afficherStatistiques() {
    const total = utilisateurs.length;

    const actifs = utilisateurs.filter(estActif).length;

    document.querySelectorAll("[data-total-users]")
      .forEach(element => {
        element.textContent = String(total);
      });

    texte("adminActive", actifs);
    texte("adminInactive", total - actifs);

    for (const code of Object.keys(roles)) {
      const nombre = utilisateurs.filter(
        utilisateur => utilisateur.codeRole === code
      ).length;

      const pourcentage = total > 0
        ? Math.round(nombre * 100 / total)
        : 0;

      document.querySelectorAll("[data-role-count]")
        .forEach(element => {
          if (element.dataset.roleCount === code) {
            element.textContent = String(nombre);
          }
        });

      document.querySelectorAll("[data-role-percent]")
        .forEach(element => {
          if (element.dataset.rolePercent === code) {
            element.textContent = pourcentage + " %";
          }
        });
    }
  }

  function afficherDerniersComptes() {
    const conteneur = document.getElementById("adminRecent");

    if (!conteneur) return;

    conteneur.replaceChildren();

    if (utilisateurs.length === 0) {
      const message = document.createElement("p");
      message.className = "text-muted p-3 mb-0";
      message.textContent = "Aucun compte enregistré.";

      conteneur.appendChild(message);
      return;
    }

    utilisateurs.slice(0, 5).forEach(utilisateur => {
      const ligne = document.createElement("div");

      ligne.className =
        "d-flex flex-wrap align-items-center " +
        "justify-content-between gap-2 p-3 border-bottom";

      const role = roles[utilisateur.codeRole];

      ligne.append(
        creerIdentite(utilisateur),
        creerBadge(
          role?.nom ?? "Rôle inconnu",
          role?.classe ?? "badge-employe"
        )
      );

      conteneur.appendChild(ligne);
    });
  }

  function afficherRoles() {
    const tbody = document.getElementById("rolesBody");

    if (!tbody) return;

    const requete = normaliser(recherche?.value);

    const resultat = utilisateurs.filter(utilisateur => {
      const role = roles[utilisateur.codeRole];

      const contenu = [
        utilisateur.prenom,
        utilisateur.nom,
        utilisateur.courriel,
        role?.nom
      ].join(" ");

      return normaliser(contenu).includes(requete);
    });

    texte(
      "rolesCount",
      resultat.length + " affiché(s) sur " +
      utilisateurs.length + " compte(s)."
    );

    if (resultat.length === 0) {
      afficherLigneMessage(
        tbody,
        utilisateurs.length === 0
          ? "Aucun compte enregistré."
          : "Aucun compte ne correspond à la recherche."
      );

      return;
    }

    const fragment = document.createDocumentFragment();

    resultat.forEach(utilisateur => {
      const ligne = document.createElement("tr");

      const identite = document.createElement("td");
      identite.appendChild(creerIdentite(utilisateur));

      const statut = document.createElement("td");
      const actif = estActif(utilisateur);

      statut.appendChild(creerBadge(
        actif ? "Actif" : "Désactivé",
        actif ? "badge-actif" : "badge-employe"
      ));

      const celluleRole = document.createElement("td");
      const role = roles[utilisateur.codeRole];

      celluleRole.appendChild(creerBadge(
        role?.nom ?? "Rôle inconnu",
        role?.classe ?? "badge-employe"
      ));

      ligne.append(identite, statut, celluleRole);
      fragment.appendChild(ligne);
    });

    tbody.replaceChildren(fragment);
  }

  async function chargerUtilisateurs() {
    erreurListe?.classList.add("d-none");

    if (boutonActualiser) {
      boutonActualiser.disabled = true;
    }

    try {
      const reponse = await fetch("/api/utilisateurs", {
        credentials: "same-origin",
        cache: "no-store",
        headers: {
          Accept: "application/json"
        }
      });

      if (reponse.redirected || reponse.status === 401) {
        throw new Error(
          "Session expirée. Reconnecte-toi comme administrateur."
        );
      }

      if (reponse.status === 403) {
        throw new Error(
          "Accès refusé. Un compte administrateur est nécessaire."
        );
      }

      if (!reponse.ok) {
        throw new Error(
          "Impossible de charger les comptes depuis le serveur."
        );
      }

      const type = reponse.headers.get("content-type") ?? "";

      if (!type.includes("application/json")) {
        throw new Error(
          "Réponse inattendue. Reconnecte-toi comme administrateur."
        );
      }

      const resultat = await reponse.json();

      if (!Array.isArray(resultat)) {
        throw new Error(
          "La liste des utilisateurs reçue est invalide."
        );
      }

      utilisateurs = [...resultat].sort(
        (a, b) => Number(b.idUtilisateur) - Number(a.idUtilisateur)
      );

      afficherStatistiques();
      afficherDerniersComptes();
      afficherRoles();

    } catch (erreur) {
      if (erreurListe) {
        erreurListe.textContent = erreur instanceof TypeError
          ? "Impossible de joindre le serveur."
          : erreur.message;

        erreurListe.classList.remove("d-none");
      }

      if (utilisateurs.length === 0) {
        afficherLigneMessage(
          document.getElementById("rolesBody"),
          "Liste indisponible."
        );

        texte("adminRecent", "Liste indisponible.");
        texte("rolesCount", "Liste indisponible.");
      }

    } finally {
      if (boutonActualiser) {
        boutonActualiser.disabled = false;
      }
    }
  }

  recherche?.addEventListener("input", afficherRoles);

  boutonActualiser?.addEventListener(
    "click",
    chargerUtilisateurs
  );

  // Création depuis le tableau de bord.
  const formulaire = document.getElementById("userForm");
  const boutonCreation = document.getElementById("createUserButton");
  const erreurCreation = document.getElementById("userError");

  if (formulaire && boutonCreation && erreurCreation) {
    formulaire.addEventListener("submit", async event => {
      event.preventDefault();

      if (boutonCreation.disabled) return;
      if (!formulaire.reportValidity()) return;

      boutonCreation.disabled = true;
      boutonCreation.textContent = "Enregistrement...";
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

        const reponseCsrf = await fetch("/api/csrf", {
          credentials: "same-origin",
          cache: "no-store"
        });

        if (!reponseCsrf.ok || reponseCsrf.redirected) {
          throw new Error(
            "Impossible de préparer l'enregistrement."
          );
        }

        const csrf = await reponseCsrf.json();

        if (!csrf.headerName || !csrf.token) {
          throw new Error(
            "Session expirée. Reconnecte-toi."
          );
        }

        const reponse = await fetch("/api/utilisateurs", {
          method: "POST",
          credentials: "same-origin",
          headers: {
            "Content-Type": "application/json",
            Accept: "application/json",
            [csrf.headerName]: csrf.token
          },
          body: JSON.stringify(donnees)
        });

        if (reponse.redirected || reponse.status === 401) {
          throw new Error(
            "Session expirée. Reconnecte-toi."
          );
        }

        const resultat = await reponse.json().catch(() => ({}));

        if (!reponse.ok) {
          throw new Error(
            reponse.status === 403
              ? "Accès refusé. Reconnecte-toi comme administrateur."
              : resultat.message || "Création du compte refusée."
          );
        }

        formulaire.reset();

        bootstrap.Modal.getOrCreateInstance(
          document.getElementById("userModal")
        ).hide();

        const toast = document.getElementById("appToast");

        if (toast) {
          toast.querySelector(".toast-body").textContent =
            "Compte créé avec succès.";

          bootstrap.Toast.getOrCreateInstance(toast).show();
        }

        await chargerUtilisateurs();

      } catch (erreur) {
        erreurCreation.textContent = erreur instanceof TypeError
          ? "Impossible de joindre le serveur."
          : erreur.message;

        erreurCreation.classList.remove("d-none");

      } finally {
        boutonCreation.disabled = false;
        boutonCreation.textContent = "Créer l'utilisateur";
      }
    });
  }

  chargerUtilisateurs();
})();