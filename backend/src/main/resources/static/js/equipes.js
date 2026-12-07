(() => {
  "use strict";
  const $ = (id) => document.getElementById(id);
  let projets = [],
    tableau = null,
    employes = [],
    selection = null,
    edition = null,
    occupe = false,
    generation = 0;
  const modal = bootstrap.Modal.getOrCreateInstance($("equipeModal"));
  const normaliser = (s) =>
    String(s ?? "")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .toLowerCase();
  const peutEcrire = () => tableau?.projet.modifiable === true;
  const projetId = () => Number($("equipesProjet").value);
  function message(id, texte) {
    $(id).textContent = texte;
    $(id).classList.remove("d-none");
  }
  function masquer(id) {
    $(id).classList.add("d-none");
  }
  function erreur(e) {
    return e instanceof TypeError
      ? "Impossible de joindre le serveur."
      : e.message;
  }
  async function lire(url, options = {}) {
    const r = await fetch(url, {
      credentials: "same-origin",
      cache: "no-store",
      ...options,
    });
    if (r.redirected || r.status === 401)
      throw new Error("Session expirée. Reconnectez-vous.");
    if (r.status === 204) return null;
    const json = (r.headers.get("content-type") || "").includes(
      "application/json",
    )
      ? await r.json()
      : null;
    if (!r.ok)
      throw new Error(
        json?.message || "Opération refusée (HTTP " + r.status + ").",
      );
    if (json === null) throw new Error("Réponse du serveur inattendue.");
    return json;
  }
  async function ecrire(url, method, body) {
    const c = await lire("/api/csrf");
    if (!c.headerName || !c.token)
      throw new Error("Jeton de sécurité indisponible.");
    return lire(url, {
      method,
      headers: {
        "Content-Type": "application/json",
        Accept: "application/json",
        [c.headerName]: c.token,
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    });
  }
  function controles() {
    $("equipesProjet").disabled = occupe || !projets.length;
    $("actualiserEquipes").disabled = occupe;
    $("nouvelleEquipe").disabled = occupe || !peutEcrire();
    document
      .querySelectorAll("#listeEquipes button,#listeMembresEquipe button")
      .forEach((b) => {
        b.disabled = occupe || (b.dataset.ecriture === "true" && !peutEcrire());
      });
    $("equipeModal")
      .querySelectorAll("button,input,select")
      .forEach((e) => (e.disabled = occupe));
    const disponibles = employes.filter(
      (u) =>
        !tableau?.equipes
          .find((e) => e.idEquipe === selection)
          ?.membres.some((m) => m.idEmploye === u.idUtilisateur),
    );
    $("equipeEmploye").disabled =
      occupe || !peutEcrire() || !selection || !disponibles.length;
    $("ajouterMembreEquipe").disabled = $("equipeEmploye").disabled;
  }
  function bouton(
    texte,
    action,
    id,
    ecriture = true,
    classe = "btn-outline-lag",
  ) {
    const b = document.createElement("button");
    b.type = "button";
    b.textContent = texte;
    b.className = "btn btn-sm mb-1 me-1 " + classe;
    b.dataset.action = action;
    b.dataset.id = String(id);
    b.dataset.ecriture = String(ecriture);
    return b;
  }
  function cellule(tr, texte) {
    const td = document.createElement("td");
    td.textContent = texte;
    tr.appendChild(td);
    return td;
  }
  function afficher() {
    $("nombreEquipes").textContent = tableau ? tableau.equipes.length : "—";
    $("nombreMembresEquipes").textContent = tableau
      ? tableau.nombreMembresDistincts
      : "—";
    $("responsableEquipes").textContent = tableau
      ? [tableau.projet.prenomGestionnaire, tableau.projet.nomGestionnaire]
          .filter(Boolean)
          .join(" ")
      : "—";
    $("equipesDroits").textContent = tableau
      ? peutEcrire()
        ? "Vous pouvez organiser les équipes de ce projet."
        : "Lecture seule : les équipes de ce projet sont consultables."
      : "";
    const q = normaliser($("rechercheEquipes").value.trim()),
      corps = $("listeEquipes");
    corps.replaceChildren();
    const liste = (tableau?.equipes || []).filter((e) =>
      normaliser(
        e.nom + " " + e.membres.map((m) => m.prenom + " " + m.nom).join(" "),
      ).includes(q),
    );
    for (const e of liste) {
      const tr = document.createElement("tr");
      if (selection === e.idEquipe) tr.className = "table-active";
      const titre = cellule(tr, "");
      titre.style.paddingLeft = 16 + Math.min(e.niveau - 1, 6) * 14 + "px";
      const nom = document.createElement("strong");
      nom.className = "d-block";
      nom.textContent = e.nom;
      const niveau = document.createElement("small");
      niveau.className = "text-muted";
      niveau.textContent = "Niveau " + e.niveau;
      titre.append(nom, niveau);
      cellule(tr, e.membres.length);
      const actions = cellule(tr, "");
      actions.appendChild(bouton("Membres", "membres", e.idEquipe, false));
      if (peutEcrire())
        for (const [libelle, action] of [
          ["Sous-équipe", "sous-equipe"],
          ["Modifier", "modifier"],
          ["Supprimer", "supprimer"],
        ])
          actions.appendChild(
            bouton(
              libelle,
              action,
              e.idEquipe,
              true,
              action === "supprimer" ? "btn-outline-danger" : "btn-outline-lag",
            ),
          );
      corps.appendChild(tr);
    }
    if (!liste.length) {
      const tr = document.createElement("tr"),
        td = cellule(
          tr,
          tableau
            ? q
              ? "Aucune équipe ne correspond à la recherche."
              : peutEcrire()
                ? "Aucune équipe. Créez un premier groupe pour ce projet."
                : "Aucune équipe dans ce projet."
            : "Sélectionnez un projet.",
        );
      td.colSpan = 3;
      td.className = "text-center text-muted py-4";
      corps.appendChild(tr);
    }
    afficherMembres();
    controles();
  }
  function afficherMembres() {
    const equipe = tableau?.equipes.find((e) => e.idEquipe === selection),
      liste = $("listeMembresEquipe");
    liste.replaceChildren();
    $("equipeSelectionneeNom").textContent = equipe
      ? equipe.nom
      : "Membres de l'équipe";
    $("equipeSelectionneeInfo").textContent = equipe
      ? equipe.membres.length + " membre(s) dans ce groupe."
      : "Sélectionnez une équipe.";
    $("ajoutMembreBloc").classList.toggle("d-none", !equipe || !peutEcrire());
    const select = $("equipeEmploye");
    select.replaceChildren(new Option("Choisir un employé", ""));
    if (equipe) {
      employes
        .filter(
          (u) => !equipe.membres.some((m) => m.idEmploye === u.idUtilisateur),
        )
        .forEach((u) =>
          select.appendChild(
            new Option(u.prenom + " " + u.nom, String(u.idUtilisateur)),
          ),
        );
      if (select.options.length === 1)
        select.options[0].textContent = "Aucun employé actif à ajouter";
      for (const m of equipe.membres) {
        const li = document.createElement("li");
        li.className =
          "list-group-item d-flex flex-wrap justify-content-between align-items-center gap-2";
        const texte = document.createElement("div"),
          nom = document.createElement("strong");
        nom.className = "d-block";
        nom.textContent = m.prenom + " " + m.nom;
        const courriel = document.createElement("small");
        courriel.className = "text-muted d-block";
        courriel.textContent = m.courriel;
        texte.append(nom, courriel);
        if (!m.estActif || m.codeRole !== "EMPLOYE") {
          const badge = document.createElement("span");
          badge.className = "badge badge-employe";
          badge.textContent = !m.estActif
            ? "Compte désactivé"
            : "Rôle du compte modifié";
          texte.appendChild(badge);
        }
        li.appendChild(texte);
        if (peutEcrire())
          li.appendChild(
            bouton(
              "Retirer",
              "retirer",
              m.idEmploye,
              true,
              "btn-outline-danger",
            ),
          );
        liste.appendChild(li);
      }
    }
    if (!equipe || !equipe.membres.length) {
      const li = document.createElement("li");
      li.className = "list-group-item text-muted py-4";
      li.textContent = equipe
        ? "Aucun membre dans cette équipe."
        : "Aucune équipe sélectionnée.";
      liste.appendChild(li);
    }
  }
  async function chargerTableau() {
    const id = projetId(),
      numero = ++generation;
    if (!id) {
      tableau = null;
      selection = null;
      employes = [];
      afficher();
      return;
    }
    const donnees = await lire("/api/projets/" + id + "/equipes");
    if (numero !== generation) return;
    tableau = donnees;
    if (!tableau.equipes.some((e) => e.idEquipe === selection))
      selection = tableau.equipes[0]?.idEquipe ?? null;
    employes = [];
    afficher();
    if (peutEcrire()) {
      try {
        const disponibles = await lire(
          "/api/projets/" + id + "/employes-disponibles",
        );
        if (numero === generation) employes = disponibles;
      } catch (e) {
        if (numero === generation)
          message(
            "equipesErreur",
            "Les équipes sont chargées, mais la liste des employés est indisponible. " +
              erreur(e),
          );
      }
    }
    if (numero === generation) afficher();
  }
  async function chargerProjets() {
    projets = await lire("/api/projets");
    const ancien = projetId(),
      url = Number(new URLSearchParams(window.location.search).get("projet"));
    const choisi =
      projets.find((p) => p.idProjet === ancien) ||
      projets.find((p) => p.idProjet === url) ||
      projets.find((p) => p.modifiable) ||
      projets[0];
    const select = $("equipesProjet");
    select.replaceChildren();
    if (!projets.length)
      select.appendChild(new Option("Aucun projet disponible", ""));
    projets.forEach((p) =>
      select.appendChild(
        new Option(p.codeProjet + " — " + p.titre, String(p.idProjet)),
      ),
    );
    select.value = choisi ? String(choisi.idProjet) : "";
    selection = null;
    await chargerTableau();
  }
  async function actualiser(rechargerProjets = false) {
    if (occupe) return;
    occupe = true;
    controles();
    masquer("equipesErreur");
    try {
      if (rechargerProjets) await chargerProjets();
      else await chargerTableau();
    } catch (e) {
      tableau = null;
      employes = [];
      afficher();
      message("equipesErreur", erreur(e));
    } finally {
      occupe = false;
      controles();
    }
  }
  function ouvrirFormulaire(id = null, parent = null) {
    if (occupe || !peutEcrire()) return;
    edition = id;
    $("equipeForm").reset();
    masquer("equipeFormErreur");
    const equipe = tableau.equipes.find((e) => e.idEquipe === id);
    $("equipeModalTitre").textContent = equipe
      ? "Modifier l'équipe"
      : parent
        ? "Créer une sous-équipe"
        : "Créer une équipe";
    $("equipeNom").value = equipe?.nom || "";
    const exclus = new Set(id ? [id] : []);
    if (id) {
      let taille;
      do {
        taille = exclus.size;
        tableau.equipes.forEach((e) => {
          if (exclus.has(e.idEquipeParente)) exclus.add(e.idEquipe);
        });
      } while (exclus.size !== taille);
    }
    const select = $("equipeParente");
    select.replaceChildren(new Option("Aucune — équipe principale", ""));
    tableau.equipes
      .filter((e) => !exclus.has(e.idEquipe))
      .forEach((e) =>
        select.appendChild(
          new Option("Niveau " + e.niveau + " — " + e.nom, String(e.idEquipe)),
        ),
      );
    select.value = String(equipe?.idEquipeParente ?? parent ?? "");
    modal.show();
  }
  async function mutation(url, method, body, texte, formulaire = false) {
    if (occupe || !peutEcrire()) return;
    occupe = true;
    controles();
    masquer(formulaire ? "equipeFormErreur" : "equipesErreur");
    masquer("equipesSucces");
    try {
      const resultat = await ecrire(url, method, body);
      if (resultat?.idEquipe) selection = resultat.idEquipe;
      if (formulaire) modal.hide();
      message("equipesSucces", texte);
      try {
        await chargerTableau();
      } catch (e) {
        message(
          "equipesErreur",
          "L'opération a réussi, mais l'actualisation a échoué. " + erreur(e),
        );
      }
    } catch (e) {
      message(formulaire ? "equipeFormErreur" : "equipesErreur", erreur(e));
    } finally {
      occupe = false;
      controles();
    }
  }
  $("nouvelleEquipe").addEventListener("click", () => ouvrirFormulaire());
  $("actualiserEquipes").addEventListener("click", () => actualiser(true));
  $("equipesProjet").addEventListener("change", () => {
    selection = null;
    masquer("equipesSucces");
    actualiser();
  });
  $("rechercheEquipes").addEventListener("input", afficher);
  $("equipeForm").addEventListener("submit", (e) => {
    e.preventDefault();
    if (occupe || !e.currentTarget.reportValidity()) return;
    mutation(
      "/api/projets/" +
        projetId() +
        "/equipes" +
        (edition === null ? "" : "/" + edition),
      edition === null ? "POST" : "PUT",
      {
        nom: $("equipeNom").value.trim(),
        idEquipeParente: $("equipeParente").value
          ? Number($("equipeParente").value)
          : null,
      },
      edition === null ? "Équipe créée." : "Équipe modifiée.",
      true,
    );
  });
  $("listeEquipes").addEventListener("click", (e) => {
    const b = e.target.closest("button[data-action]");
    if (!b || b.disabled || occupe) return;
    const id = Number(b.dataset.id),
      equipe = tableau.equipes.find((e) => e.idEquipe === id);
    if (!equipe) return;
    if (b.dataset.action === "membres") {
      selection = id;
      afficher();
    } else if (b.dataset.action === "modifier") ouvrirFormulaire(id);
    else if (b.dataset.action === "sous-equipe") ouvrirFormulaire(null, id);
    else if (b.dataset.action === "supprimer") {
      const confirmationNom = window.prompt(
        "Supprimer l'équipe « " +
          equipe.nom +
          " » ? Les affectations aux tâches seront conservées. Les sous-équipes doivent d'abord être déplacées ou supprimées. Recopiez le nom pour confirmer :",
      );
      if (confirmationNom === null) return;
      if (confirmationNom.trim() !== equipe.nom) {
        message(
          "equipesErreur",
          "Le nom ne correspond pas. Aucune équipe n'a été supprimée.",
        );
        return;
      }
      mutation(
        "/api/projets/" + projetId() + "/equipes/" + id,
        "DELETE",
        { confirmationNom: confirmationNom.trim() },
        "Équipe supprimée. Les affectations aux tâches sont conservées.",
      );
    }
  });
  $("ajoutMembreForm").addEventListener("submit", (e) => {
    e.preventDefault();
    if (occupe || !selection || !e.currentTarget.reportValidity()) return;
    mutation(
      "/api/projets/" + projetId() + "/equipes/" + selection + "/membres",
      "POST",
      { idEmploye: Number($("equipeEmploye").value) },
      "Membre ajouté. Ses affectations aux tâches restent inchangées.",
    );
  });
  $("listeMembresEquipe").addEventListener("click", (e) => {
    const b = e.target.closest("button[data-action='retirer']");
    if (!b || b.disabled || occupe || !selection) return;
    const equipe = tableau.equipes.find((e) => e.idEquipe === selection),
      m = equipe.membres.find((m) => m.idEmploye === Number(b.dataset.id));
    if (
      m &&
      window.confirm(
        "Retirer " +
          m.prenom +
          " " +
          m.nom +
          " de l'équipe « " +
          equipe.nom +
          " » ? Ses affectations aux tâches seront conservées.",
      )
    )
      mutation(
        "/api/projets/" +
          projetId() +
          "/equipes/" +
          selection +
          "/membres/" +
          m.idEmploye,
        "DELETE",
        undefined,
        "Membre retiré de cette équipe. Ses autres équipes et ses affectations sont conservées.",
      );
  });
  actualiser(true);
})();
