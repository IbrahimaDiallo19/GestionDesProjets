# L2.1 Modification des comptes

Cette livraison ajoute Modifier dans la liste des utilisateurs et PUT /api/utilisateurs/{id}.
Champs modifiables : prénom, nom, courriel et rôle. Le mot de passe et le statut sont conservés.
Le serveur valide les champs et refuse un courriel déjà utilisé par un autre compte (409).
Un compte absent renvoie 404 ; une demande invalide renvoie 400.
Les API utilisateurs restent réservées aux administrateurs, avec protection CSRF sur les écritures.

## Installation

1. Enregistrer LAG_L2_1_Modification_comptes.zip sur le Bureau.
2. Dans PowerShell, se placer à la racine de GestionDesProjets-1 et vérifier la branche avec git branch --show-current.
   La branche prévue est sprint-5-lot2-administration.
3. Arrêter l'application avec Ctrl+C dans son terminal.
4. Extraire depuis la racine :

```powershell
Expand-Archive -LiteralPath "$env:USERPROFILE\Desktop\LAG_L2_1_Modification_comptes.zip" -DestinationPath . -Force
cd backend
.\mvnw.cmd test "-Dtest=UtilisateurModificationTest,VerificationCompteFilterTest"
.\mvnw.cmd spring-boot:run
```

Le ZIP contient seulement les fichiers ajoutés ou modifiés, leurs tests et cette documentation.
Il ne contient aucun pom.xml de remplacement, aucune propriété de connexion et aucun SQL.
Aucune migration MySQL n'est nécessaire pour L2.1.
Les pages et scripts remplacés correspondent à l'archive Guide_LAG_sources fournie.

## Vérifications dans le navigateur

1. Se connecter comme administrateur, ouvrir Utilisateurs et recharger avec Ctrl+F5.
2. Modifier un autre compte : vérifier les valeurs préremplies, puis changer son prénom et enregistrer.
3. Vérifier la liste, la recherche et les filtres. Recharger la page pour vérifier la persistance.
4. Enregistrer sans changer le courriel : cela doit réussir.
5. Essayer le courriel d'un autre utilisateur : l'erreur doit s'afficher sans perdre les valeurs du formulaire.
6. Fermer puis rouvrir Nouvel utilisateur : le mot de passe et le statut initial doivent réapparaître.
7. Ouvrir une session du compte cible dans un autre navigateur. Modifier son rôle depuis l'administration.
   À la prochaine requête protégée, cette ancienne session doit être refusée. Reconnexion dans le nouvel espace.
8. Vérifier aussi le changement de courriel : reconnexion avec le nouveau courriel et le même mot de passe.
9. Sans session administrateur, une tentative PUT doit être refusée. Sans CSRF valide, une écriture doit être refusée.

Le changement de ses propres nom/prénom actualise l'en-tête. Un changement de son propre courriel ou rôle impose
une reconnexion. Pour les essais de rôle, utiliser un autre compte et conserver un administrateur actif.
Le filtre vérifie l'identité et le rôle au début de chaque requête protégée ; il n'annule pas une requête déjà en cours.

## Validation effectuée

Compilation de tous les fichiers Java de l'archive avec Java 21, Spring Boot 3.5.16 et un POM temporaire de validation.
Neuf tests Java réussis : six pour la modification et la validation, trois pour les sessions.
La compilation locale utilise le compilateur Eclipse, faute de javac dans l'environnement de validation.
Le POM temporaire et la configuration locale des mocks ne sont pas livrés ; le POM original doit être conservé.
Syntaxe de utilisateurs.js vérifiée avec node --check.
Les essais de navigation et MySQL restent à réaliser sur l'installation Windows avec le POM réel du projet.

## Commit après validation locale

Depuis la racine, ajouter uniquement les fichiers de cette sous-partie :

```powershell
git add backend/src/main/java/com/lag/gestion_projets/config/SecurityConfig.java backend/src/main/java/com/lag/gestion_projets/config/VerificationCompteFilter.java backend/src/main/java/com/lag/gestion_projets/controller/UtilisateurController.java backend/src/main/java/com/lag/gestion_projets/dto/ModificationUtilisateurRequest.java backend/src/main/java/com/lag/gestion_projets/repository/UtilisateurRepository.java backend/src/main/java/com/lag/gestion_projets/service/UtilisateurService.java backend/src/main/resources/static/admin/utilisateurs.html backend/src/main/resources/static/js/utilisateurs.js backend/src/test/java/com/lag/gestion_projets/UtilisateurModificationTest.java backend/src/test/java/com/lag/gestion_projets/VerificationCompteFilterTest.java docs/lot2/L2_1_modification_comptes.md
git --no-pager diff --cached --stat
git commit -m "Sprint 5 L2.1 : modification des informations et roles des comptes"
```

Ne pas inclure la suite L2.2 avant sa réalisation. Ce commit n'ajoute pas les boutons d'activation/désactivation,
la suppression des comptes ou l'envoi de courriels.
