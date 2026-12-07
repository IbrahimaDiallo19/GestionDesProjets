package com.lag.gestion_projets;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.sql.*;
import org.junit.jupiter.api.Test;

class CommentaireSchemaTest {

  @Test
  void contraintesSqlProtegentAuteurEtDiscussion() throws Exception {
    Path p = Path.of("../database/lot2_commentaires.sql");
    if (!Files.exists(p)) p = Path.of("database/lot2_commentaires.sql");
    String sql = Files.readString(p)
      .replaceAll("(?im)^USE[^;]+;", "")
      .replace(
        "ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci",
        ""
      );
    try (
      Connection c = DriverManager.getConnection(
        "jdbc:h2:mem:commentaires_ddl;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "sa",
        ""
      );
      Statement s = c.createStatement()
    ) {
      s.execute("create table tache(id_tache int primary key)");
      s.execute("create table utilisateur(id_utilisateur int primary key)");
      s.execute("insert into tache values(1),(2)");
      s.execute("insert into utilisateur values(1)");
      for (String requete : sql.split(";"))
        if (!requete.isBlank()) s.execute(requete);
      s.execute(
        "insert into commentaire(id_commentaire,id_tache,id_auteur,contenu,date_publication) values(1,1,1,'Message',CURRENT_TIMESTAMP)"
      );
      assertThrows(SQLException.class, () ->
        s.execute(
          "insert into commentaire(id_tache,id_auteur,id_parent,contenu,date_publication) values(2,1,1,'Interdit',CURRENT_TIMESTAMP)"
        )
      );
      s.execute(
        "insert into commentaire(id_commentaire,id_tache,id_auteur,id_parent,contenu,date_publication) values(3,1,1,1,'Réponse',CURRENT_TIMESTAMP)"
      );
      assertThrows(SQLException.class, () ->
        s.execute("delete from commentaire where id_commentaire=1")
      );
      assertThrows(SQLException.class, () ->
        s.execute("delete from utilisateur where id_utilisateur=1")
      );
      assertThrows(SQLException.class, () ->
        s.execute("delete from tache where id_tache=1")
      );
      for (String requete : sql.split(";"))
        if (!requete.isBlank()) s.execute(requete);
      try (ResultSet rs = s.executeQuery("select count(*) from commentaire")) {
        rs.next();
        assertEquals(2, rs.getInt(1));
      }
      s.execute("delete from commentaire where id_commentaire=3");
      s.execute("delete from commentaire where id_commentaire=1");
    }
  }
}
