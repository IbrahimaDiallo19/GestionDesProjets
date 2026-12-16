import java.io.Console;
import java.sql.*;
import java.util.Arrays;
import java.util.Locale;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

// Outil local réservé à l'installation, sans route HTTP.
class PremierAdmin {
    public static void main(String[] args) throws Exception {
        Console console = System.console();
        if (console == null) throw new IllegalStateException("Utiliser un terminal interactif.");
        String mail = console.readLine("Courriel du premier administrateur LAG : ").strip().toLowerCase(Locale.ROOT);
        if (mail.length() > 100 || !mail.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
            throw new IllegalArgumentException("Courriel invalide.");
        char[] pwd = console.readPassword("Nouveau mot de passe LAG (14 à 64 caractères ASCII imprimables) : ");
        char[] confirmation = console.readPassword("Confirmation : ");
        String hash;
        try {
            if (!Arrays.equals(pwd, confirmation) || !new String(pwd).matches("[ -~]{14,64}"))
                throw new IllegalArgumentException("Mot de passe invalide ou confirmation différente.");
            hash = new BCryptPasswordEncoder(12).encode(java.nio.CharBuffer.wrap(pwd));
        } finally {
            Arrays.fill(pwd, '\0');
            Arrays.fill(confirmation, '\0');
        }
        try (Connection db = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/uqac_gestion_projets_db",
                System.getenv("SPRING_DATASOURCE_USERNAME"), System.getenv("SPRING_DATASOURCE_PASSWORD"));
             Statement sql = db.createStatement()) {
            try (ResultSet lock = sql.executeQuery("SELECT GET_LOCK('lag.premier_admin', 5)")) {
                if (!lock.next() || lock.getInt(1) != 1) throw new SQLException("Installation déjà en cours.");
            }
            try (ResultSet users = sql.executeQuery("SELECT 1 FROM utilisateur LIMIT 1")) {
                if (users.next()) throw new IllegalStateException("Base déjà peuplée. Aucun compte créé.");
            }
            try (PreparedStatement insert = db.prepareStatement("""
                    INSERT INTO utilisateur (nom, prenom, courriel, mot_de_passe_hash, id_role, est_actif)
                    SELECT 'LAG', 'Administration', ?, ?, id_role, 1 FROM `role`
                    WHERE code_role = 'ADMIN'
                    """)) {
                insert.setString(1, mail);
                insert.setString(2, hash);
                if (insert.executeUpdate() != 1)
                    throw new IllegalStateException("Base déjà peuplée ou rôle ADMIN absent. Aucun compte créé.");
                console.printf("Compte créé. Choisir l'espace Administrateur.%n");
            }
        }
    }
}
