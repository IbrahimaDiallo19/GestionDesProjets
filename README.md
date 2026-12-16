# LAG Projets

Application Web de gestion de projets et de suivi du temps pour LAG Inc. Elle permet de planifier le travail, de répartir les tâches et de comparer les heures estimées aux heures saisies par les employés.

**UQAC · 6GEI505-01 — Méthodes de gestion de projets informatiques · Automne 2026**

[Installation](#installation-sous-windows) · [Tests](#tests) · [Backlog GitHub](https://github.com/IbrahimaDiallo19/GestionDesProjets/issues?q=is%3Aissue) · [Pull requests fusionnées](https://github.com/IbrahimaDiallo19/GestionDesProjets/pulls?q=is%3Apr+is%3Amerged)

## Les trois espaces

| Profil | Actions principales |
| --- | --- |
| Administrateur | Créer et modifier les comptes, gérer les rôles et les statuts, renvoyer les accès provisoires et consulter les projets. |
| Gestionnaire | Créer un projet ou partir d’un modèle, organiser les équipes, affecter les tâches, suivre le Kanban et approuver ou rejeter les feuilles de temps. |
| Employé | Consulter ses tâches, échanger dans les commentaires, saisir ses heures et soumettre ses feuilles de temps. |

## Du projet à la feuille de temps

1. Le gestionnaire crée un projet. L’application génère un code unique et désigne le créateur comme responsable.
2. Le gestionnaire décompose le travail en tâches et sous-tâches. Les équipes regroupent les employés du projet ; les affectations aux tâches restent individuelles.
3. L’employé saisit son temps sur une tâche finale qui lui est affectée. Une tâche finale est une tâche sans sous-tâche.
4. L’employé soumet une feuille par projet et par semaine. En cas de rejet, il peut consulter le motif, corriger sa feuille et la soumettre à nouveau. Une feuille approuvée est verrouillée.

**Exemple de calcul :** si la tâche « Préparer la livraison » contient deux tâches finales estimées à 3 h et 5 h, son estimation est de 8 h. Le total du projet compte ces 8 h une seule fois. Les heures réellement travaillées proviennent des saisies des employés.

## Installation sous Windows

Prérequis : Git, JDK 21, MySQL 8.4 et PowerShell. Le projet utilise Spring Boot et le wrapper Maven fourni dans `backend`. Le premier lancement nécessite une connexion Internet pour télécharger les dépendances.

### 1. Récupérer le code

```powershell
git clone https://github.com/IbrahimaDiallo19/GestionDesProjets.git
cd GestionDesProjets
java -version
Get-Service MySQL84
```

### 2. Préparer MySQL

Spring Boot se connecte par défaut à `uqac_gestion_projets_db` sur `localhost:3306`. Hibernate vérifie le schéma au démarrage (`ddl-auto=validate`).

**Installation neuve uniquement.** Depuis la racine du dépôt, dans PowerShell, utiliser le client MySQL 8.4 en mode batch. Adapter son chemin si nécessaire. Le mot de passe demandé est celui de MySQL.

```powershell
cmd.exe /d /c '""%ProgramFiles%\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -p --default-character-set=utf8mb4 < "database\installation.sql""'
if ($LASTEXITCODE -ne 0) { throw "Import interrompu : vérifier l'erreur MySQL avant de continuer." }
```

Le [script complet](database/installation.sql) affiche dix tables et trois rôles. Il s'arrête si la base existe déjà. Ne pas utiliser `--force`. Sur une installation existante, passer à la vérification ci-dessous.

**Scripts historiques :** ils sont déjà intégrés au schéma complet. Ne pas les rejouer après l’installation.

| Script | Fonction |
| --- | --- |
| [lot1_temps.sql](database/lot1_temps.sql) | Crée les feuilles et les saisies de temps. **Supprime les deux tables existantes et leurs données avant de les recréer.** |
| [lot2_acces_provisoires.sql](database/lot2_acces_provisoires.sql) | Ajoute les champs de gestion des accès provisoires et du suivi des courriels. |
| [lot2_equipes.sql](database/lot2_equipes.sql) | Crée les équipes et leurs liens avec les employés. |
| [lot2_commentaires.sql](database/lot2_commentaires.sql) | Ajoute les commentaires et les réponses. |

Dans le client MySQL, à l’invite `mysql>`, vérifier la base :

```sql
USE uqac_gestion_projets_db;
SHOW TABLES;
SELECT code_role FROM role;
```

La version du Sprint 5 comporte 10 tables et trois rôles : `ADMIN`, `GESTIONNAIRE` et `EMPLOYE`.

### 3. Configurer et démarrer le serveur

Dans PowerShell, depuis la racine du dépôt, renseigner les identifiants **MySQL** de la session :

```powershell
cd backend
$env:SPRING_DATASOURCE_USERNAME = Read-Host "Utilisateur MySQL"
$env:SPRING_DATASOURCE_PASSWORD = (Get-Credential -UserName $env:SPRING_DATASOURCE_USERNAME -Message "Connexion MySQL").GetNetworkCredential().Password
```

### 4. Créer le premier administrateur (base neuve seulement)

Avant de démarrer le serveur, dans le même terminal PowerShell ouvert dans `backend`, lancer [PremierAdmin.java](database/PremierAdmin.java) avec le JDK 21. L’outil utilise les identifiants MySQL définis à l’étape 3 et refuse la création si un utilisateur existe déjà.

```powershell
.\mvnw.cmd dependency:copy-dependencies "-DincludeScope=runtime" "-DoutputDirectory=target/admin-libs"
if ($LASTEXITCODE -ne 0) { throw "Dépendances indisponibles." }
java --class-path "target/admin-libs/*" ..\database\PremierAdmin.java
```

Indiquer son courriel et choisir un mot de passe LAG personnel distinct du mot de passe MySQL. Le mot de passe est saisi sans affichage et seul son hachage BCrypt est enregistré. Ce premier compte ne nécessite pas de courriel d’activation.

### 5. Configurer les courriels et lancer LAG

Pour envoyer les accès par courriel, définir aussi les variables suivantes avant le démarrage. Utiliser un mot de passe d’application Gmail et garder les identifiants hors du dépôt.

```powershell
$env:LAG_GMAIL_ADRESSE = Read-Host "Adresse Gmail d'envoi"
$env:LAG_GMAIL_MOT_DE_PASSE_APPLICATION = (Get-Credential -UserName $env:LAG_GMAIL_ADRESSE -Message "Mot de passe d'application Gmail").GetNetworkCredential().Password
$env:LAG_URL_APPLICATION = "http://localhost:8080"
```

Lancer l’application dans la même fenêtre :

```powershell
.\mvnw.cmd spring-boot:run
```

Ouvrir [http://localhost:8080](http://localhost:8080), choisir l’espace correspondant à son rôle et utiliser ses identifiants LAG. À la première connexion avec un mot de passe provisoire, choisir un nouveau mot de passe. Pour arrêter le serveur, utiliser **Ctrl+C**.

## Tests

Depuis `backend`, avec une base locale de test configurée dans la session PowerShell :

```powershell
.\mvnw.cmd test
```

Les rapports Maven se trouvent dans `backend/target/surefire-reports/`. Pour vérifier le parcours complet, créer une tâche finale, l’affecter à un employé, soumettre une feuille puis confirmer que son approbation empêche toute modification.

## Organisation du dépôt

- [Code Java](backend/src/main/java/com/lag/gestion_projets/) : contrôleurs REST, services métier, DTO, entités, accès aux données et sécurité.
- [Interface Web](backend/src/main/resources/static/) : pages HTML par rôle, styles CSS et scripts JavaScript.
- [Tests automatisés](backend/src/test/java/) : tests unitaires et d’intégration.
- [Historique de main](https://github.com/IbrahimaDiallo19/GestionDesProjets/commits/main/) : évolution de la version intégrée.

## Équipe

Ibrahima Diallo · Thierry Joël Rabi Conombo · Djan Ibrahim Doumbia · Thoroum Wilson Djasra
