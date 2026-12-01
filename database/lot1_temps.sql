-- =====================================================================
-- LAG Projets - Sprint 5 - Lot 1 (L1.1) : stockage du temps
-- Tables : feuille_temps, saisie_temps
-- Base   : uqac_gestion_projets_db (MySQL 8.4)
-- Suit les conventions de la base existante : ids INT AUTO_INCREMENT,
-- noms en snake_case, statuts en VARCHAR contrôlés par CHECK.
-- =====================================================================

USE `uqac_gestion_projets_db`;

-- ---------------------------------------------------------------------
-- Feuille de temps : une par employé, par projet et par semaine (US-15).
-- La semaine est identifiée par son lundi : la date contient aussi l'année.
-- Une feuille APPROUVEE est verrouillée (US-16, ENF-04) ; le verrou est
-- déduit du statut et contrôlé par le service Java.
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `saisie_temps`;
DROP TABLE IF EXISTS `feuille_temps`;

CREATE TABLE `feuille_temps` (
  `id_feuille`       int          NOT NULL AUTO_INCREMENT,
  `id_employe`       int          NOT NULL,
  `id_projet`        int          NOT NULL,
  `semaine_debut`    date         NOT NULL COMMENT 'Lundi de la semaine',
  `statut_feuille`   varchar(20)  NOT NULL DEFAULT 'BROUILLON',
  `date_soumission`  datetime     DEFAULT NULL,
  `id_approbateur`   int          DEFAULT NULL,
  `date_decision`    datetime     DEFAULT NULL,
  `motif_rejet`      varchar(500) DEFAULT NULL,
  PRIMARY KEY (`id_feuille`),
  UNIQUE KEY `uk_feuille_employe_projet_semaine` (`id_employe`, `id_projet`, `semaine_debut`),
  KEY `idx_feuille_projet` (`id_projet`),
  KEY `idx_feuille_approbateur` (`id_approbateur`),
  CONSTRAINT `fk_feuille_employe`     FOREIGN KEY (`id_employe`)     REFERENCES `utilisateur` (`id_utilisateur`),
  CONSTRAINT `fk_feuille_projet`      FOREIGN KEY (`id_projet`)      REFERENCES `projet` (`id_projet`),
  CONSTRAINT `fk_feuille_approbateur` FOREIGN KEY (`id_approbateur`) REFERENCES `utilisateur` (`id_utilisateur`),
  CONSTRAINT `ck_feuille_statut` CHECK (`statut_feuille` IN ('BROUILLON', 'SOUMISE', 'REJETEE', 'APPROUVEE')),
  CONSTRAINT `ck_feuille_lundi`  CHECK (WEEKDAY(`semaine_debut`) = 0),
  CONSTRAINT `ck_feuille_motif_rejet` CHECK (`statut_feuille` <> 'REJETEE' OR `motif_rejet` IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- ---------------------------------------------------------------------
-- Saisie de temps : une durée sur une tâche, à une date, avec une note
-- (US-13). Les règles suivantes sont vérifiées par le service Java :
--   - la tâche est une tâche finale, affectée à l'employé et non terminée ;
--   - la tâche appartient au projet de la feuille ;
--   - date_travail est comprise entre le lundi et le dimanche de la feuille ;
--   - la feuille est en BROUILLON ou REJETEE (US-13, US-14).
-- ---------------------------------------------------------------------
CREATE TABLE `saisie_temps` (
  `id_saisie`          int           NOT NULL AUTO_INCREMENT,
  `id_feuille`         int           NOT NULL,
  `id_tache`           int           NOT NULL,
  `date_travail`       date          NOT NULL,
  `heures`             decimal(4,2)  NOT NULL,
  `note`               varchar(255)  NOT NULL,
  `date_creation`      datetime      NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `date_modification`  datetime      DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_saisie`),
  KEY `idx_saisie_feuille` (`id_feuille`),
  KEY `idx_saisie_tache` (`id_tache`),
  CONSTRAINT `fk_saisie_feuille` FOREIGN KEY (`id_feuille`) REFERENCES `feuille_temps` (`id_feuille`),
  CONSTRAINT `fk_saisie_tache`   FOREIGN KEY (`id_tache`)   REFERENCES `tache` (`id_tache`),
  CONSTRAINT `ck_saisie_heures`  CHECK (`heures` > 0 AND `heures` <= 24)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
