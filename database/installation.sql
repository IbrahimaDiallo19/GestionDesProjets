-- LAG Projets / MySQL 8.4 / Installation neuve uniquement, en mode batch sans --force
SET NAMES utf8mb4;
CREATE DATABASE uqac_gestion_projets_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE uqac_gestion_projets_db;

CREATE TABLE `role` (
  `id_role` int NOT NULL AUTO_INCREMENT,
  `code_role` varchar(20) NOT NULL,
  `description` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id_role`),
  UNIQUE KEY `code_role` (`code_role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `utilisateur` (
  `id_utilisateur` int NOT NULL AUTO_INCREMENT,
  `nom` varchar(50) NOT NULL,
  `prenom` varchar(50) NOT NULL,
  `courriel` varchar(100) NOT NULL,
  `mot_de_passe_hash` varchar(255) NOT NULL,
  `id_role` int NOT NULL,
  `est_actif` tinyint(1) DEFAULT '1',
  `changement_mot_de_passe_requis` tinyint(1) NOT NULL DEFAULT '0',
  `acces_provisoire_consomme` tinyint(1) NOT NULL DEFAULT '0',
  `acces_provisoire_expire_le` datetime DEFAULT NULL,
  `version_acces` bigint NOT NULL DEFAULT '0',
  `statut_courriel` varchar(30) NOT NULL DEFAULT 'NON_APPLICABLE',
  PRIMARY KEY (`id_utilisateur`),
  UNIQUE KEY `courriel` (`courriel`),
  KEY `id_role` (`id_role`),
  CONSTRAINT `utilisateur_ibfk_1` FOREIGN KEY (`id_role`) REFERENCES `role` (`id_role`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `projet` (
  `id_projet` int NOT NULL AUTO_INCREMENT,
  `code_projet` varchar(20) NOT NULL,
  `titre` varchar(100) NOT NULL,
  `description` text,
  `id_gestionnaire` int NOT NULL,
  `est_template` tinyint(1) DEFAULT '0',
  `heures_estimees_totales` decimal(8,2) DEFAULT '0.00',
  `date_debut` date DEFAULT NULL,
  `date_echeance` date DEFAULT NULL,
  `statut_projet` varchar(20) NOT NULL DEFAULT 'ACTIF',
  PRIMARY KEY (`id_projet`),
  UNIQUE KEY `code_projet` (`code_projet`),
  KEY `id_gestionnaire` (`id_gestionnaire`),
  CONSTRAINT `projet_ibfk_1` FOREIGN KEY (`id_gestionnaire`) REFERENCES `utilisateur` (`id_utilisateur`),
  CONSTRAINT `ck_projet_statut` CHECK ((`statut_projet` in ('ACTIF','EN_ATTENTE','COMPLETE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `tache` (
  `id_tache` int NOT NULL AUTO_INCREMENT,
  `id_projet` int NOT NULL,
  `id_tache_parente` int DEFAULT NULL,
  `nom_tache` varchar(100) NOT NULL,
  `description` text,
  `statut_tache` varchar(20) NOT NULL DEFAULT 'ACTIVE',
  `heures_estimees` decimal(6,2) NOT NULL DEFAULT '0.00',
  `date_echeance` date DEFAULT NULL,
  PRIMARY KEY (`id_tache`),
  KEY `fk_tache_projet` (`id_projet`),
  KEY `fk_tache_parente` (`id_tache_parente`),
  CONSTRAINT `fk_tache_parente` FOREIGN KEY (`id_tache_parente`) REFERENCES `tache` (`id_tache`) ON DELETE CASCADE,
  CONSTRAINT `fk_tache_projet` FOREIGN KEY (`id_projet`) REFERENCES `projet` (`id_projet`) ON DELETE CASCADE,
  CONSTRAINT `ck_tache_heures` CHECK ((`heures_estimees` >= 0)),
  CONSTRAINT `ck_tache_statut` CHECK ((`statut_tache` in ('ACTIVE','EN_ATTENTE','EN_REVISION','TERMINEE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `affectation_tache` (
  `id_tache` int NOT NULL,
  `id_employe` int NOT NULL,
  PRIMARY KEY (`id_tache`,`id_employe`),
  KEY `idx_affectation_employe` (`id_employe`),
  CONSTRAINT `fk_affectation_employe` FOREIGN KEY (`id_employe`) REFERENCES `utilisateur` (`id_utilisateur`),
  CONSTRAINT `fk_affectation_tache` FOREIGN KEY (`id_tache`) REFERENCES `tache` (`id_tache`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `equipe` (
  `id_equipe` int NOT NULL AUTO_INCREMENT,
  `id_projet` int NOT NULL,
  `id_equipe_parente` int DEFAULT NULL,
  `nom` varchar(100) NOT NULL,
  PRIMARY KEY (`id_equipe`),
  UNIQUE KEY `uk_equipe_projet` (`id_equipe`,`id_projet`),
  KEY `idx_equipe_projet` (`id_projet`),
  KEY `idx_equipe_parente_projet` (`id_equipe_parente`,`id_projet`),
  CONSTRAINT `fk_equipe_parente_projet` FOREIGN KEY (`id_equipe_parente`, `id_projet`) REFERENCES `equipe` (`id_equipe`, `id_projet`) ON DELETE RESTRICT,
  CONSTRAINT `fk_equipe_projet` FOREIGN KEY (`id_projet`) REFERENCES `projet` (`id_projet`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `membre_equipe` (
  `id_equipe` int NOT NULL,
  `id_employe` int NOT NULL,
  PRIMARY KEY (`id_equipe`,`id_employe`),
  KEY `idx_membre_employe` (`id_employe`),
  CONSTRAINT `fk_membre_employe` FOREIGN KEY (`id_employe`) REFERENCES `utilisateur` (`id_utilisateur`) ON DELETE RESTRICT,
  CONSTRAINT `fk_membre_equipe` FOREIGN KEY (`id_equipe`) REFERENCES `equipe` (`id_equipe`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `feuille_temps` (
  `id_feuille` int NOT NULL AUTO_INCREMENT,
  `id_employe` int NOT NULL,
  `id_projet` int NOT NULL,
  `semaine_debut` date NOT NULL COMMENT 'Lundi de la semaine',
  `statut_feuille` varchar(20) NOT NULL DEFAULT 'BROUILLON',
  `date_soumission` datetime DEFAULT NULL,
  `id_approbateur` int DEFAULT NULL,
  `date_decision` datetime DEFAULT NULL,
  `motif_rejet` varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id_feuille`),
  UNIQUE KEY `uk_feuille_employe_projet_semaine` (`id_employe`,`id_projet`,`semaine_debut`),
  KEY `idx_feuille_projet` (`id_projet`),
  KEY `idx_feuille_approbateur` (`id_approbateur`),
  CONSTRAINT `fk_feuille_approbateur` FOREIGN KEY (`id_approbateur`) REFERENCES `utilisateur` (`id_utilisateur`),
  CONSTRAINT `fk_feuille_employe` FOREIGN KEY (`id_employe`) REFERENCES `utilisateur` (`id_utilisateur`),
  CONSTRAINT `fk_feuille_projet` FOREIGN KEY (`id_projet`) REFERENCES `projet` (`id_projet`),
  CONSTRAINT `ck_feuille_lundi` CHECK ((weekday(`semaine_debut`) = 0)),
  CONSTRAINT `ck_feuille_motif_rejet` CHECK (((`statut_feuille` <> 'REJETEE') or (`motif_rejet` is not null))),
  CONSTRAINT `ck_feuille_statut` CHECK ((`statut_feuille` in ('BROUILLON','SOUMISE','REJETEE','APPROUVEE')))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `saisie_temps` (
  `id_saisie` int NOT NULL AUTO_INCREMENT,
  `id_feuille` int NOT NULL,
  `id_tache` int NOT NULL,
  `date_travail` date NOT NULL,
  `heures` decimal(4,2) NOT NULL,
  `note` varchar(255) NOT NULL,
  `date_creation` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `date_modification` datetime DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_saisie`),
  KEY `idx_saisie_feuille` (`id_feuille`),
  KEY `idx_saisie_tache` (`id_tache`),
  CONSTRAINT `fk_saisie_feuille` FOREIGN KEY (`id_feuille`) REFERENCES `feuille_temps` (`id_feuille`),
  CONSTRAINT `fk_saisie_tache` FOREIGN KEY (`id_tache`) REFERENCES `tache` (`id_tache`),
  CONSTRAINT `ck_saisie_heures` CHECK (((`heures` > 0) and (`heures` <= 24)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `commentaire` (
  `id_commentaire` int NOT NULL AUTO_INCREMENT,
  `id_tache` int NOT NULL,
  `id_auteur` int NOT NULL,
  `id_parent` int DEFAULT NULL,
  `contenu` varchar(4000) NOT NULL,
  `date_publication` datetime(6) NOT NULL,
  `date_modification` datetime(6) DEFAULT NULL,
  `a_recu_reponse` tinyint(1) NOT NULL DEFAULT '0',
  PRIMARY KEY (`id_commentaire`),
  UNIQUE KEY `uk_commentaire_tache` (`id_commentaire`,`id_tache`),
  KEY `idx_commentaire_tache` (`id_tache`),
  KEY `idx_commentaire_auteur` (`id_auteur`),
  KEY `idx_commentaire_parent_tache` (`id_parent`,`id_tache`),
  CONSTRAINT `fk_commentaire_auteur` FOREIGN KEY (`id_auteur`) REFERENCES `utilisateur` (`id_utilisateur`) ON DELETE RESTRICT,
  CONSTRAINT `fk_commentaire_parent_tache` FOREIGN KEY (`id_parent`, `id_tache`) REFERENCES `commentaire` (`id_commentaire`, `id_tache`) ON DELETE RESTRICT,
  CONSTRAINT `fk_commentaire_tache` FOREIGN KEY (`id_tache`) REFERENCES `tache` (`id_tache`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO `role` VALUES (1,'ADMIN','Administrateur'),(2,'GESTIONNAIRE','Gestionnaire de projet'),(3,'EMPLOYE','Employé');

SHOW TABLES;
SELECT code_role FROM `role`;
