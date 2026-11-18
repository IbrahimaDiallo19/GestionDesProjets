(() => {
  "use strict";

  const formulaire = document.getElementById("loginForm");

  if (!formulaire) return;

  const message = document.getElementById("loginError");
  const bouton = formulaire.querySelector('[type="submit"]');
  const toggle = document.getElementById("togglePassword");
  const motDePasse = document.getElementById("password");

  if (toggle && motDePasse) {
    toggle.addEventListener("click", () => {
      const visible = motDePasse.type === "password";

      motDePasse.type = visible ? "text" : "password";

      toggle.setAttribute("aria-pressed", String(visible));

      toggle.setAttribute(
        "aria-label",
        visible ? "Masquer le mot de passe" : "Afficher le mot de passe"
      );

      toggle.innerHTML = visible
        ? '<i class="bi bi-eye-slash"></i>'
        : '<i class="bi bi-eye"></i>';
    });
  }

  const parametres = new URLSearchParams(window.location.search);

  if (parametres.has("error")) {
    message.textContent =
      message.textContent =
  "Connexion refusée. Vérifie ton courriel, ton mot de passe, le statut de ton compte et l’espace choisi.";

    message.classList.remove("d-none");
  }

  formulaire.addEventListener("submit", async (event) => {
    event.preventDefault();

    if (bouton.disabled) return;

    bouton.disabled = true;
    message.classList.add("d-none");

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

      let champ = formulaire.querySelector("[data-csrf]");

      if (!champ) {
        champ = document.createElement("input");
        champ.type = "hidden";
        champ.dataset.csrf = "";

        formulaire.appendChild(champ);
      }

      champ.name = csrf.parameterName;
      champ.value = csrf.token;

      const courriel = document.getElementById("email");
      courriel.value = courriel.value.trim();

      // Envoi normal du formulaire à Spring Security.
      HTMLFormElement.prototype.submit.call(formulaire);

    } catch (erreur) {
      message.textContent =
        "Impossible de préparer la connexion. Vérifie que le serveur fonctionne.";

      message.classList.remove("d-none");
      bouton.disabled = false;
    }
  });
})();