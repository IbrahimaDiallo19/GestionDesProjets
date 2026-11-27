# Manuel — Gestion du temps

Application LAG Projets · Sprint 5, lot 1 · Version du 26 novembre 2026

Ce manuel explique comment **saisir ses heures**, **soumettre sa feuille de temps** et, pour le gestionnaire, **approuver ou rejeter** les feuilles et **suivre les écarts** entre heures estimées et réelles.

Les captures utilisent des données de démonstration.

## Sommaire

1. [Le cycle d'une feuille de temps](#1-le-cycle-dune-feuille-de-temps)
2. [Employé : saisir ses heures](#2-employé--saisir-ses-heures)
3. [Employé : consulter et soumettre sa feuille](#3-employé--consulter-et-soumettre-sa-feuille)
4. [Employé : corriger une feuille rejetée](#4-employé--corriger-une-feuille-rejetée)
5. [Employé : historique et heures effectuées](#5-employé--historique-et-heures-effectuées)
6. [Gestionnaire : approuver ou rejeter une feuille](#6-gestionnaire--approuver-ou-rejeter-une-feuille)
7. [Gestionnaire et administrateur : suivre les heures et les écarts](#7-gestionnaire-et-administrateur--suivre-les-heures-et-les-écarts)
8. [Règles et messages d'erreur](#8-règles-et-messages-derreur)

---

## 1. Le cycle d'une feuille de temps

Une **feuille de temps** regroupe les heures d'un employé pour **une semaine** (du lundi au dimanche) et **un projet**. Elle est créée automatiquement à la première saisie.

| Statut | Qui agit | L'employé peut modifier ses heures ? |
| --- | --- | --- |
| **Brouillon** | L'employé saisit ses heures, puis soumet | Oui |
| **Soumise** | Le gestionnaire du projet vérifie | Non |
| **Rejetée** | L'employé corrige selon le motif, puis soumet à nouveau | Oui |
| **Approuvée** | Personne : la feuille est verrouillée définitivement | Non |

```
Brouillon ──soumettre──▶ Soumise ──approuver──▶ Approuvée (verrouillée)
    ▲                       │
    └──── corriger ◀── rejeter (motif obligatoire)
```

---

## 2. Employé : saisir ses heures

Menu **Saisie du temps**.

![Saisie du temps](images/01-saisie-du-temps.png)

1. **Tâche affectée** : choisissez la tâche. Seules les tâches qui acceptent des heures sont proposées :
   - tâches **qui vous sont affectées** ;
   - tâches **finales** (sans sous-tâches) ;
   - tâches **non terminées**.

   Une tâche en retard reste disponible : un avertissement rouge s'affiche.
2. **Date** : le jour travaillé. Une date future est refusée.
3. **Durée** : entre 0,25 et 24 heures, par quarts d'heure.
4. **Note** : obligatoire. Décrivez brièvement le travail effectué.
5. Cliquez sur **Enregistrer**. La saisie apparaît dans **Saisies récentes**.

Dans **Saisies récentes** (60 derniers jours) :

- le **crayon** charge la saisie dans le formulaire pour la modifier, puis **Mettre à jour** ;
- la **corbeille** la supprime, après confirmation ;
- **Verrouillée** ou **En vérification** signifie que la feuille est approuvée ou soumise : la saisie ne peut plus changer.

---

## 3. Employé : consulter et soumettre sa feuille

Menu **Mes feuilles de temps**.

![Feuille hebdomadaire](images/02-feuille-hebdomadaire.png)

- La grille affiche une ligne par tâche et une colonne par jour, avec le **total par jour** et le **total par tâche**.
- **Total du projet** : les heures de cette feuille. **Total de la semaine** : vos heures de la semaine, tous projets confondus.
- Le **sélecteur de projet** apparaît si vous avez travaillé sur plusieurs projets dans la semaine : chaque projet a sa propre feuille.
- Les **flèches** changent de semaine ; **Cette semaine** revient à la semaine en cours.

Pour soumettre :

1. Vérifiez vos heures : après la soumission, vous ne pourrez plus les modifier.
2. Cliquez sur **Soumettre la feuille**, puis confirmez.
3. Le statut passe à **Soumise** : la feuille est envoyée au gestionnaire du projet.

Pour ajouter ou corriger une heure, utilisez la page **Saisie du temps** : cette page sert à consulter et à soumettre.

---

## 4. Employé : corriger une feuille rejetée

Si le gestionnaire rejette votre feuille, le **motif du rejet** s'affiche en rouge.

![Feuille rejetée](images/03-feuille-rejetee.png)

1. Lisez le motif.
2. Corrigez vos saisies dans **Saisie du temps** : elles sont de nouveau modifiables.
3. Revenez sur **Mes feuilles de temps** et cliquez sur **Soumettre la feuille**.

---

## 5. Employé : historique et heures effectuées

Menu **Historique des feuilles** : toutes vos feuilles, de la plus récente à la plus ancienne.

![Historique des feuilles](images/04-historique.png)

- Recherchez par projet et filtrez par **mois** ou par **statut**.
- Le motif d'un rejet s'affiche sous le statut.
- **Ouvrir** affiche la feuille de la semaine et du projet concernés.

Menu **Mes tâches** : la colonne **Heures effectuées** indique vos heures sur chaque tâche, et la part déjà approuvée. Pour une tâche parente, ce sont vos heures sur toute sa branche.

![Mes tâches et heures effectuées](images/05-mes-taches-heures.png)

---

## 6. Gestionnaire : approuver ou rejeter une feuille

Menu **Approbation des feuilles**. Le compteur du menu indique le nombre de feuilles en attente.

![Approbation des feuilles](images/06-approbation.png)

- À gauche : les feuilles des **projets dont vous êtes responsable**. Par défaut, seules les feuilles **à approuver** s'affichent. Filtrez par employé, semaine, projet ou statut.
- À droite : la feuille sélectionnée, avec la grille de la semaine, le total déclaré et **les notes de chaque saisie**.

**Approuver** : cliquez sur **Approuver et verrouiller**, puis confirmez. La feuille et ses saisies sont verrouillées définitivement, pour tous les rôles.

**Rejeter** : cliquez sur **Rejeter**, écrivez le **motif** (obligatoire, 500 caractères au plus), puis **Rejeter et renvoyer**. La feuille redevient modifiable par l'employé, qui voit votre motif.

![Motif du rejet](images/07-rejet-motif.png)

Seule une feuille **soumise** peut être approuvée ou rejetée. Si deux personnes agissent en même temps sur la même feuille, la seconde reçoit un message : la décision n'est jamais enregistrée deux fois.

---

## 7. Gestionnaire et administrateur : suivre les heures et les écarts

Les heures réelles s'affichent sous les estimations dans les écrans existants.

![Tâches et écarts](images/08-taches-ecarts.png)

| Écran | Information ajoutée |
| --- | --- |
| Tableau de bord, Projets | Sous le budget : heures réelles et heures restantes, ou dépassement en rouge |
| Tâches du projet | Sous chaque estimation : heures réelles et écart. Sous « Estimation totale » : heures réelles, approuvées et écart du projet |
| Kanban | Sous « Estimation des tâches » : heures réelles, approuvées et écart du projet |

**Règles de calcul**

- **Heures estimées** : une tâche finale garde son estimation ; une tâche parente additionne ses tâches finales.
- **Heures réelles** : toutes les saisies, approuvées ou non, additionnées de la tâche jusqu'au projet. Chaque saisie n'est comptée qu'**une seule fois**.
- **Heures approuvées** : seulement les saisies des feuilles approuvées.
- **Écart = heures réelles − heures estimées**. Un écart **positif**, affiché en rouge, signale un **dépassement**.

---

## 8. Règles et messages d'erreur

| Message | Signification | Que faire |
| --- | --- | --- |
| « Cette tâche ne vous est pas affectée. » | La tâche n'est pas à votre nom | Demandez l'affectation au gestionnaire |
| « Les heures se saisissent uniquement sur une tâche finale. » | La tâche a des sous-tâches | Saisissez sur la sous-tâche concernée |
| « Cette tâche est terminée… » | La tâche est fermée | Demandez au gestionnaire de la rouvrir si nécessaire |
| « La feuille … est soumise / approuvée : aucune saisie n'y est possible. » | La semaine est déjà envoyée ou verrouillée | Attendez la décision, ou contactez le gestionnaire |
| « La note est obligatoire… » | Champ Note vide | Décrivez le travail effectué |
| « La durée doit être comprise entre 0,01 et 24 heures… » | Durée invalide | Corrigez la durée |
| « Cette saisie porterait la journée … au-delà de 24 heures. » | Total de la journée trop élevé, tous projets confondus | Vérifiez vos autres saisies du jour |
| « La feuille est vide… » | Aucune heure à soumettre | Saisissez au moins une heure |
| « Le motif du rejet est obligatoire… » | Rejet sans explication | Indiquez ce que l'employé doit corriger |
| « Session expirée. Reconnectez-vous. » | Connexion expirée | Reconnectez-vous |

Toutes ces règles sont vérifiées **par le serveur** : elles s'appliquent même si quelqu'un tente de contourner l'interface.
