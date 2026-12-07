package com.lag.gestion_projets;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.sql.*;
import org.junit.jupiter.api.Test;

class EquipeSchemaTest {

  @Test
  void contraintesDeLaMigrationProtegentLesLiens() throws Exception {
    Path fichier = Path.of("../database/lot2_equipes.sql");
    if (!Files.exists(fichier)) fichier = Path.of("database/lot2_equipes.sql");
    // Le mode MySQL H2 exerce les contraintes ; seuls USE et les options d'encodage MySQL sont retirés.
    String sql = Files.readString(fichier)
      .replaceAll("(?im)^USE[^;]+;", "")
      .replace(
        "ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci",
        ""
      );
    try (
      Connection c = DriverManager.getConnection(
        "jdbc:h2:mem:equipes_ddl;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "sa",
        ""
      );
      Statement s = c.createStatement()
    ) {
      s.execute("create table projet(id_projet int primary key)");
      s.execute("create table utilisateur(id_utilisateur int primary key)");
      s.execute("insert into projet values(1),(2)");
      s.execute("insert into utilisateur values(1)");
      for (String instruction : sql.split(";"))
        if (!instruction.isBlank()) s.execute(instruction);
      s.execute(
        "insert into equipe(id_equipe,id_projet,nom) values(1,1,'Racine'),(2,2,'Autre projet')"
      );
      assertThrows(SQLException.class, () ->
        s.execute(
          "insert into equipe(id_equipe,id_projet,id_equipe_parente,nom) values(3,2,1,'Interdit')"
        )
      );
      s.execute(
        "insert into equipe(id_equipe,id_projet,id_equipe_parente,nom) values(4,1,1,'Sous-equipe')"
      );
      s.execute("insert into membre_equipe values(1,1),(4,1)");
      assertThrows(SQLException.class, () ->
        s.execute("insert into membre_equipe values(4,1)")
      );
      assertThrows(SQLException.class, () ->
        s.execute("delete from utilisateur where id_utilisateur=1")
      );
      assertThrows(SQLException.class, () ->
        s.execute("delete from projet where id_projet=1")
      );
      assertThrows(SQLException.class, () ->
        s.execute("delete from equipe where id_equipe=1")
      );
      for (String instruction : sql.split(";"))
        if (!instruction.isBlank()) s.execute(instruction);
      try (ResultSet r = s.executeQuery("select count(*) from membre_equipe")) {
        r.next();
        assertEquals(2, r.getInt(1));
      }
      s.execute("delete from equipe where id_equipe=4");
      try (ResultSet r = s.executeQuery("select count(*) from membre_equipe")) {
        r.next();
        assertEquals(1, r.getInt(1));
      }
    }
  }
}
