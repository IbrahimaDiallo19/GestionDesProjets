USE uqac_gestion_projets_db;

ALTER TABLE utilisateur
    ADD COLUMN changement_mot_de_passe_requis BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN acces_provisoire_consomme BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN acces_provisoire_expire_le DATETIME NULL,
    ADD COLUMN version_acces BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN statut_courriel VARCHAR(30) NOT NULL DEFAULT 'NON_APPLICABLE';
