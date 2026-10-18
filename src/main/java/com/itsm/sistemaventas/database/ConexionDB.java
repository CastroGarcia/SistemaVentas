package com.itsm.sistemaventas.database;

import com.itsm.sistemaventas.security.Role;
import com.itsm.sistemaventas.security.Session;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;


public class ConexionDB {

    private static final String CONFIG_FILE = "/db.properties";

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
        return DriverManager.getConnection(url, user, password);
    }

    private static synchronized Properties loadConfig() throws SQLException {
        if (config != null) return config;

        try (InputStream in = ConexionDB.class.getResourceAsStream(CONFIG_FILE)) {
            if (in == null) {
                throw new SQLException("No se encontró db.properties en src/main/resources. ");
            }
            Properties props = new Properties();
            props.load(in);
            config = props;
            return config;
        } catch (IOException e) {
            throw new SQLException("No se pudo leer db.properties: " + e.getMessage(), e);
        }
    }
}
