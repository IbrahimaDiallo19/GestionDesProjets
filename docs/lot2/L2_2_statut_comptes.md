# L2.2 Activation et désactivation des comptes

Prérequis : commit L2.1 ac601d7 installé.

## Fonctionnement

La liste des utilisateurs propose Désactiver sur un compte actif et Activer sur un compte inactif.
Une confirmation identifie la personne et son courriel. Annuler n'envoie aucune demande.
Après succès, le badge et la liste filtrée sont mis à jour. Les comptes restent présents dans le total des utilisateurs.
Les totaux actifs/inactifs du tableau de bord se rechargent à sa prochaine ouverture ou actualisation.

La désactivation conserve les projets, affectations, feuilles de temps et le mot de passe.
Un compte inactif ne peut plus se connecter. Une session existante est refusée à sa prochaine requête protégée
par le filtre livré en L2.1. Une requête déjà en cours n'est pas annulée. La réactivation permet une nouvelle connexion.

## Contrôles serveur

PATCH /api/utilisateurs/{id}/statut reçoit estActif et statutActuel, deux booléens obligatoires.
L'accès est réservé à ADMIN par la configuration existante ; les écritures requièrent le jeton CSRF.
Le statut actuel empêche une demande fondée sur une ancienne liste d'écraser une décision plus récente (409).
La modification des informations et les changements de statut partagent les mêmes verrous transactionnels,
afin de préserver les données lors de demandes concurrentes.
Un compte absent renvoie 404. Une demande mal formée ou incomplète renvoie 400.

Deux protections évitent de perdre l'accès à l'administration :
- un administrateur ne peut pas désactiver son propre compte ; un autre administrateur doit le faire ;
- au moins un administrateur actif doit être conservé, y compris lors d'un changement de rôle.
Les protections s'appliquent aussi aux appels directs des API. Un refus renvoie 409 avec une explication.

## Installation depuis la racine du projet

Arrêter l'application, puis enregistrer le ZIP sur le Bureau.

```powershell
$ErrorActionPreference = "Stop"
Set-Location "C:\Users\Ibrahima\Desktop\gestion des projets\GestionDesProjets-1"
$archiveLot2 = "$env:USERPROFILE\Desktop\LAG_L2_2_Statut_comptes.zip"
if (-not (Test-Path -LiteralPath $archiveLot2)) { throw "Placez le ZIP sur le Bureau." }
Expand-Archive -LiteralPath $archiveLot2 -DestinationPath . -Force
Set-Location .\backend
.\mvnw.cmd test "-Dtest=UtilisateurModificationTest,VerificationCompteFilterTest,StatutUtilisateurTest"
.\mvnw.cmd spring-boot:run
```

Aucune migration MySQL. Aucun remplacement du pom.xml ou des propriétés de connexion.
Le ZIP contient seulement les changements par rapport à L2.1 ; conserver les autres fichiers.
Le test de modification L2.1 est adapté au verrou partagé ajouté pour les écritures.

## Essais sur l'application

1. Connexion administrateur et Ctrl+F5 sur Utilisateurs.
2. Cliquer sur Désactiver pour un autre compte, puis Annuler : son statut doit rester Actif.
3. Confirmer sa désactivation : vérifier le badge et le filtre Désactivé.
4. Recharger la page pour vérifier la persistance.
5. Tenter une connexion du compte désactivé dans un autre navigateur : refus attendu.
6. Si une session du compte cible était déjà ouverte, y charger une page protégée : session refusée.
7. Activer à nouveau le compte, puis se reconnecter avec son mot de passe habituel.
8. Tenter de désactiver son propre compte : refus expliqué, statut conservé.
9. Vérifier que le formulaire Modifier fonctionne encore et qu'il ne change pas le statut.
10. Vérifier les compteurs actifs/inactifs en rechargeant le tableau de bord administrateur.

Les nouveaux tests couvrent les changements de statut, les refus de données invalides, la concurrence logique,
la conservation des données, les protections des administrateurs, le refus d'une session désactivée et
la disponibilité du compte dans le service de connexion. Le scénario navigateur et la persistance MySQL
restent à vérifier sur l'installation Windows avec le POM réel du projet.

Faire le commit L2.2 seulement après cette validation. La suppression et les courriels appartiennent aux sous-parties suivantes.

Validation locale : compilation Java 21 avec le POM de validation Spring Boot 3.5.16 ; 21 tests réussis (6 modification, 4 sessions, 11 statut). Syntaxe JavaScript vérifiée avec node --check.
