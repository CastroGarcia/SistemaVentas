package com.itsm.sistemaventas.tools;

import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.security.PasswordHasher;
import com.itsm.sistemaventas.security.Session;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Herramienta de uso único: cifra con BCrypt las contraseñas que todavía están en texto plano en users.password.
 * <p>
 * Sin argumentos solo muestra qué usuarios cambiarían y no escribe nada.
 * Con el argumento {@code --apply} los actualiza, todos o ninguno (una sola transacción).
 * Se puede repetir sin riesgo: omite las contraseñas que ya son un hash.
 */
@SuppressWarnings({"SqlResolve", "SqlNoDataSourceInspection"})

public final class PasswordMigration {

    private record PlainTextUser(int id, String username, String password) {
    }

    private PasswordMigration() {
    }

    public static void main(String[] args) {
        boolean apply = args.length > 0 && "--apply".equals(args[0]);

        // ConexionDB elige el usuario de BD según el rol de la sesión: aquí se necesita el de administrador
        Session.start(0, 0, "migracion", "admin");

        try (Connection con = ConexionDB.getConnection()) {
            con.setAutoCommit(false);
            try {
                migrate(con, apply);
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            System.out.println("No se pudo completar la migración: " + e.getMessage());
        }
    }

    private static void migrate(Connection con, boolean apply) throws SQLException {
        List<PlainTextUser> pending = findPlainTextUsers(con);

        if (pending.isEmpty()) {
            System.out.println("Todas las contraseñas ya están cifradas. No hay nada que hacer.");
            return;
        }

        System.out.println("Usuarios con la contraseña en texto plano (" + pending.size() + "):");
        pending.forEach(user -> System.out.println("  - " + user.username()));

        if (!apply) {
            System.out.println("Simulación: no se cambió nada. Ejecuta con el argumento --apply para cifrarlas.");
            return;
        }

        hashPasswords(con, pending);
        con.commit();
        System.out.println("Listo: " + pending.size() + " contraseña(s) cifradas con BCrypt.");
    }

    /** Usuarios cuya contraseña no es un hash BCrypt. Se omiten las vacías, que de todos modos no podrían iniciar sesión. */
    private static List<PlainTextUser> findPlainTextUsers(Connection con) throws SQLException {
        List<PlainTextUser> pending = new ArrayList<>();

        try (PreparedStatement ps = con.prepareStatement("SELECT user_id, username, password FROM users");
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                String password = rs.getString("password");
                boolean hasPlainText = password != null && !password.isBlank() && !PasswordHasher.isHashed(password);
                if (hasPlainText) {
                    pending.add(new PlainTextUser(rs.getInt("user_id"), rs.getString("username"), password));
                }
            }
        }
        return pending;
    }

    private static void hashPasswords(Connection con, List<PlainTextUser> users) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("UPDATE users SET password = ? WHERE user_id = ?")) {
            for (PlainTextUser user : users) {
                ps.setString(1, PasswordHasher.hash(user.password()));
                ps.setInt(2, user.id());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}