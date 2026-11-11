# Backend — LAG Projets

Application Spring Boot (Java 21, Spring Boot 3.5, Thymeleaf, Spring Data JPA, MySQL).

## Ce qui fonctionne (sprint 3)

- Table `utilisateur` dans MySQL : prénom, nom, courriel (unique) et date de création.
- Page **Administrateur > Utilisateurs** (`/admin/utilisateurs`) reliée à la base :
  - la liste vient de MySQL, triée par nom puis prénom ;
  - le bouton « Nouvel utilisateur » enregistre le compte dans la base ;
  - un champ vide, un courriel invalide ou un courriel déjà utilisé affiche un message clair.
- Les autres pages du dossier `frontend/` sont servies telles quelles (données fictives) pour que la navigation continue de marcher.

La connexion, les rôles et Spring Security viendront dans un prochain sprint.

## Organisation du code (MVC)

```
backend/src/main/java/com/lag/projets/
├── model/        Utilisateur (entité JPA) et UtilisateurForm (formulaire validé)
├── repository/   UtilisateurRepository (Spring Data JPA)
├── service/      UtilisateurService (règles métier : courriel unique, nettoyage)
└── controller/   UtilisateurController (GET pour afficher, POST pour créer)
backend/src/main/resources/
├── application.properties
└── templates/admin/utilisateurs.html   page Thymeleaf issue de la maquette
```

Les fichiers de `frontend/` (CSS, JS, pages) sont copiés automatiquement par Maven dans le site au moment de la compilation : il n'y a pas de copie à maintenir à la main.

## Lancer l'application

1. Installer **Java 21** et **MySQL 8** (sous Windows : MySQL Installer).
2. Démarrer MySQL. La base `lag_projets` est créée automatiquement au premier lancement.
3. Copier `src/main/resources/application-local.properties.example` en `application-local.properties` (même dossier) et y mettre son utilisateur et son mot de passe MySQL. Ce fichier n'est pas envoyé sur GitHub.
4. Dans le dossier `backend` :
   - Windows : `mvnw.cmd spring-boot:run`
   - macOS / Linux : `./mvnw spring-boot:run`
5. Ouvrir http://localhost:8080/admin/utilisateurs

Les tables sont créées ou mises à jour par Hibernate au démarrage (`ddl-auto=update`).

## Tests

```
./mvnw test        (ou mvnw.cmd test sous Windows)
```

Les tests JUnit utilisent une base H2 en mémoire : MySQL n'a pas besoin d'être démarré.
