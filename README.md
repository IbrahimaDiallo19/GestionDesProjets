# GestionDesProjets — LAG Projets

Application web de **gestion de projets et du temps** pour l'entreprise LAG.
Elle propose trois espaces selon le rôle de l'utilisateur :

- **Gestionnaire** : suivi des projets, Kanban, modèles, équipes et approbation des feuilles de temps
- **Employé** : tâches affectées, saisie du temps et feuilles de temps hebdomadaires
- **Administrateur** : gestion des utilisateurs, des rôles et de l'ensemble des projets

## État du projet

| Sprint | Période | Contenu | Statut |
|---|---|---|---|
| Sprint 2 | 3 au 10 novembre 2026 | Front-end des trois espaces (HTML, CSS, Bootstrap) et mise à jour du diagramme de base de données | En revue |

Le front-end utilise pour l'instant des **données fictives** : il n'y a ni connexion à MySQL ni authentification réelle.

## Structure du dépôt

```
GestionDesProjets/
├── docs/
│   └── cahier-des-charges/   Cahier des charges (Word et PDF)
├── frontend/
│   ├── index.html            Page d'accueil : choix de l'espace
│   ├── css/style.css         Styles communs (couleurs, gabarit, composants)
│   ├── js/main.js            Interactions (recherche, totaux, fenêtres)
│   ├── gestionnaire/         7 pages
│   ├── employe/              6 pages
│   └── admin/                5 pages
├── .gitignore
└── README.md
```

## Lancer le front-end

1. Cloner le dépôt :
   ```
   git clone https://github.com/IbrahimaDiallo19/GestionDesProjets.git
   ```
2. Ouvrir le dossier dans VS Code.
3. Ouvrir `frontend/index.html` dans un navigateur, ou faire un clic droit puis **Open with Live Server** (extension Live Server).

Une connexion Internet est nécessaire : Bootstrap, Bootstrap Icons et la police Inter sont chargés en ligne.

## Pages

| Espace | Pages |
|---|---|
| Gestionnaire | Connexion, Tableau de bord, Projets, Kanban, Modèles, Équipes, Approbation des feuilles |
| Employé | Connexion, Mes tâches, Détail d'une tâche, Saisie du temps, Mes feuilles de temps, Historique |
| Administrateur | Connexion, Tableau de bord, Utilisateurs, Rôles, Tous les projets |

## Technologies

- HTML5 et CSS3
- [Bootstrap 5.3](https://getbootstrap.com/) et [Bootstrap Icons](https://icons.getbootstrap.com/)
- JavaScript (sans framework) pour les interactions de base
- Maquettes conçues dans Figma

## Équipe

| Membre | Rôle au sprint 2 |
|---|---|
| Thierry Joel | Structure commune et espace gestionnaire |
| Djan Ibrahim | Espace employé |
| Ibrahima | Espace administrateur et vérification de la navigation |
| Wilson | Diagramme de base de données |

## Méthode de travail

Chaque tâche suit le même cycle :

1. Se placer sur `main` et récupérer la dernière version :
   ```
   git checkout main
   git pull
   ```
2. Créer une branche liée à l'issue :
   ```
   git checkout -b frontend/nom-de-la-tache
   ```
3. Enregistrer et envoyer son travail :
   ```
   git add .
   git commit -m "Description courte du changement"
   git push -u origin frontend/nom-de-la-tache
   ```
4. Ouvrir une **pull request** vers `main` sur GitHub, avec `Closes #numéro` dans la description pour la relier à son issue.
5. Faire relire la PR par un autre membre, qui la fusionne après vérification.

Règles de l'équipe :

- On ne modifie jamais `main` directement.
- Chaque membre utilise **son propre compte GitHub**.
- Les noms de branches commencent par le domaine : `frontend/`, `docs/`, `bd/`…
- Les sections communes de `style.css` (variables et gabarit) ne se modifient qu'après accord de l'équipe.
