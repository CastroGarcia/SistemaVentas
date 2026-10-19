package com.itsm.sistemaventas.database;

import com.itsm.sistemaventas.security.Role;
import com.itsm.sistemaventas.security.Session;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Conexión a Aiven. Cada rol se conecta con SU PROPIO usuario de BD (ver ss-aiven-users-permissions.sql),
 * así que aunque un bug de la interfaz mostrara una función de más, MySQL rechaza lo que ese rol no puede hacer.
 * <p>
 * Las credenciales se leen de db.properties (src/main/resources), que NO se sube a GitHub.
 * Plantilla: db.properties.example.
 */
public class ConexionDB {

    private static final String CONFIG_FILE = "/db.properties";

    /** Perfil usado antes de iniciar sesión: solo puede leer users y actualizar last_login. */
    private static final String LOGIN_PROFILE = "login";

    private static Properties config;   // se carga la primera vez que se necesita

    /**
     * Conexión con el usuario de BD del rol que inició sesión.
     * Si todavía no hay sesión (pantalla de login) usa el perfil "login".
     */
    public static Connection getConnection() throws SQLException {
        Role role = Session.getRole();
        return open(role == null ? LOGIN_PROFILE : role.dbKey());
    }

    /** Conexión mínima para validar usuario y contraseña en el login. */
    public static Connection getLoginConnection() throws SQLException {
        return open(LOGIN_PROFILE);
    }

    private static Connection open(String profile) throws SQLException {
        Properties cfg = loadConfig();

        String user = cfg.getProperty("db." + profile + ".user");
        String password = cfg.getProperty("db." + profile + ".password");
        if (user == null || user.isBlank() || password == null || password.isBlank()
                || password.equals("CAMBIAR")) {
            throw new SQLException("Falta configurar db." + profile + ".user / db." + profile
                    + ".password en db.properties");
        }

        // SSL es obligatorio en Aiven
        String url = "jdbc:mysql://" + cfg.getProperty("db.host") + ":" + cfg.getProperty("db.port")
                + "/" + cfg.getProperty("db.name") + "?sslMode=REQUIRED";
        Connection con = DriverManager.getConnection(url, user, password);

        // Se avisa a la BD quién es el usuario de la aplicación: los triggers de activity_logs leen @app_user
        String appUser = Session.getUsername();
        if (appUser != null) {
            try (PreparedStatement ps = con.prepareStatement("SET @app_user = ?")) {
                ps.setString(1, appUser);
                ps.executeUpdate();
            } catch (SQLException e) {
                con.close();
                throw e;
            }
        }
        return con;
    }

    private static synchronized Properties loadConfig() throws SQLException {
        if (config != null) return config;

        try (InputStream in = ConexionDB.class.getResourceAsStream(CONFIG_FILE)) {
            if (in == null) {
                throw new SQLException("No se encontró db.properties en src/main/resources. "
                        + "Copia db.properties.example como db.properties y llena las contraseñas.");
            }
            Properties props = new Properties();
            props.load(in);
            config = props;
            return config;
        } catch (IOException e) {
            throw new SQLException("No se pudo leer db.properties: " + e.getMessage(), e);
        }
    }

    /** Prueba cada perfil de BD, útil para comprobar que el script SQL y db.properties coinciden. */
    public static void main(String[] args) {
        String[] profiles = {LOGIN_PROFILE, "admin", "seller", "warehouse", "manager", "viewer"};
        for (String profile : profiles) {
            try (Connection con = open(profile)) {
                System.out.println("OK     " + profile + " -> conectó como " + con.getMetaData().getUserName());
            } catch (SQLException e) {
                System.out.println("FALLÓ  " + profile + " -> " + e.getMessage()
                        + " (código SQL " + e.getErrorCode() + ")");
            }
        }
    }
}
