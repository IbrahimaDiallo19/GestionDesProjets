(() => {
  "use strict";

  const nomElement = document.getElementById("profilNom");
  const initialesElement = document.getElementById("profilInitiales");
  const roleElement = document.getElementById("profilRole");
  const logoutButton = document.getElementById("logoutButton");

  function afficherErreur(message) {
    let alerte = document.getElementById("profilErreur");

    if (!alerte) {
      alerte = document.createElement("div");
      alerte.id = "profilErreur";
      alerte.className = "alert alert-danger";
      alerte.setAttribute("role", "alert");

      const contenu = document.querySelector("main") || document.body;
      contenu.prepend(alerte);
    }

    alerte.textContent = message;
  }

  async function chargerProfil() {
    if (!nomElement) return;

    try {
      const reponse = await fetch("/api/moi", {
        cache: "no-store"
      });

      if (reponse.redirected || reponse.status === 401) {
        window.location.replace("/index.html");
        return;
      }

      if (!reponse.ok) {
        throw new Error("Profil indisponible.");
      }

      const utilisateur = await reponse.json();

      nomElement.textContent =
        utilisateur.prenom + " " + utilisateur.nom;

      initialesElement.textContent = (
        utilisateur.prenom.charAt(0) +
        utilisateur.nom.charAt(0)
      ).toLocaleUpperCase("fr");

      const roles = {
        ADMIN: {
          libelle: "Administrateur",
          classe: "badge-administrateur"
        },
        GESTIONNAIRE: {
          libelle: "Gestionnaire",
          classe: "badge-gestionnaire"
        },
        EMPLOYE: {
          libelle: "Employé",
          classe: "badge-employe"
        }
      };

      const role = roles[utilisateur.codeRole];

      roleElement.textContent = role
        ? role.libelle
        : utilisateur.codeRole;

      roleElement.className = role
        ? "badge " + role.classe
        : "badge";

    } catch (erreur) {
      nomElement.textContent = "Profil indisponible";
      initialesElement.textContent = "?";

      afficherErreur(
        "Impossible de charger le profil. Actualise la page ou reconnecte-toi."
      );
    }
  }

  if (logoutButton) {
    logoutButton.addEventListener("click", async () => {
      if (logoutButton.disabled) return;

      logoutButton.disabled = true;

      try {
        const reponse = await fetch("/api/csrf", {
          cache: "no-store"
        });

        if (!reponse.ok) {
          throw new Error("Jeton indisponible.");
        }

        const csrf = await reponse.json();

        if (!csrf.parameterName || !csrf.token) {
          throw new Error("Jeton invalide.");
        }

        const formulaire = document.createElement("form");
        formulaire.method = "post";
        formulaire.action = "/logout";
        formulaire.hidden = true;

        const champ = document.createElement("input");
        champ.type = "hidden";
        champ.name = csrf.parameterName;
        champ.value = csrf.token;

        formulaire.appendChild(champ);
        document.body.appendChild(formulaire);
        formulaire.submit();

      } catch (erreur) {
        afficherErreur(
          "Impossible de terminer la déconnexion. Réessaie."
        );

        logoutButton.disabled = false;
      }
    });
  }

  chargerProfil();
})();