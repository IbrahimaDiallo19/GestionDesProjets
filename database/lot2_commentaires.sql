USE uqac_gestion_projets_db;
CREATE TABLE IF NOT EXISTS commentaire (
 id_commentaire INT NOT NULL AUTO_INCREMENT,
 id_tache INT NOT NULL,
 id_auteur INT NOT NULL,
 id_parent INT NULL,
 contenu VARCHAR(4000) NOT NULL,
 date_publication DATETIME(6) NOT NULL,
 date_modification DATETIME(6) NULL,
 a_recu_reponse BOOLEAN NOT NULL DEFAULT FALSE,
 PRIMARY KEY(id_commentaire),
 UNIQUE KEY uk_commentaire_tache(id_commentaire,id_tache),
 KEY idx_commentaire_tache(id_tache),
 KEY idx_commentaire_auteur(id_auteur),
 KEY idx_commentaire_parent_tache(id_parent,id_tache),
 CONSTRAINT fk_commentaire_tache FOREIGN KEY(id_tache) REFERENCES tache(id_tache) ON DELETE RESTRICT,
 CONSTRAINT fk_commentaire_auteur FOREIGN KEY(id_auteur) REFERENCES utilisateur(id_utilisateur) ON DELETE RESTRICT,
 CONSTRAINT fk_commentaire_parent_tache FOREIGN KEY(id_parent,id_tache) REFERENCES commentaire(id_commentaire,id_tache) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
