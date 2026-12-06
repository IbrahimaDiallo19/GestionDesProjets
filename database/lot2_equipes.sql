USE uqac_gestion_projets_db;

CREATE TABLE IF NOT EXISTS equipe (
    id_equipe INT NOT NULL AUTO_INCREMENT,
    id_projet INT NOT NULL,
    id_equipe_parente INT NULL,
    nom VARCHAR(100) NOT NULL,
    PRIMARY KEY (id_equipe),
    UNIQUE KEY uk_equipe_projet (id_equipe, id_projet),
    KEY idx_equipe_projet (id_projet),
    KEY idx_equipe_parente_projet (id_equipe_parente, id_projet),
    CONSTRAINT fk_equipe_projet FOREIGN KEY (id_projet) REFERENCES projet (id_projet) ON DELETE RESTRICT,
    CONSTRAINT fk_equipe_parente_projet FOREIGN KEY (id_equipe_parente, id_projet)
        REFERENCES equipe (id_equipe, id_projet) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS membre_equipe (
    id_equipe INT NOT NULL,
    id_employe INT NOT NULL,
    PRIMARY KEY (id_equipe, id_employe),
    KEY idx_membre_employe (id_employe),
    CONSTRAINT fk_membre_equipe FOREIGN KEY (id_equipe) REFERENCES equipe (id_equipe) ON DELETE CASCADE,
    CONSTRAINT fk_membre_employe FOREIGN KEY (id_employe) REFERENCES utilisateur (id_utilisateur) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
