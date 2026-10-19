package com.itsm.sistemaventas.DAO;

import com.itsm.sistemaventas.model.Users;
import com.itsm.sistemaventas.security.PasswordHasher;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class UsersDAO {
    private final Connection conexion;

    public UsersDAO(Connection conexion) {
        this.conexion = conexion;
    }

    public boolean registerUser(Users user) {
        String sql = "INSERT INTO users (username, password, role, is_active, employee_id) VALUES (?, ?, ?, ?, ?)";

        try(PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, toStoredPassword(user.getPassword()));
            ps.setString(3, user.getRole());
            ps.setInt(4, user.getIs_active());
            ps.setInt(5, user.getEmployee_id());

            ps.executeUpdate();
            System.out.println("Usuario registrado");
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Users> searchUser(int userId) {
        List<Users> users = new ArrayList<>();
        String sql = "SELECT user_id, username, password, role, is_active, created_at, updated_at, last_login, employee_id FROM users WHERE user_id = ?";

        try(PreparedStatement ps = conexion.prepareStatement(sql)){
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while(rs.next()) {
                    users.add(new Users(
                            rs.getInt("user_id"),
                            rs.getString("username"),
                            rs.getString("password"),
                            rs.getString("role"),
                            rs.getInt("is_active"),
                            rs.getString("created_at"),
                            rs.getString("updated_at"),
                            rs.getString("last_login"),
                            rs.getInt(("employee_id"))
                    ));
                }
            }
        } catch (SQLException e){
            e.printStackTrace();
        }

        return users;
    }

    public boolean updateUser(Users users) {
        String sql = "UPDATE users SET username=?, password=?, role=?, is_active=?, employee_id=? WHERE user_id=?";

        try(PreparedStatement ps = conexion.prepareStatement(sql)){
            ps.setString(1, users.getUsername());
            ps.setString(2, toStoredPassword(users.getPassword()));
            ps.setString(3, users.getRole());
            ps.setInt(4, users.getIs_active());
            ps.setInt(5, users.getEmployee_id());
            ps.setInt(6, users.getUser_id());

            boolean actualizado = ps.executeUpdate() > 0;
            if (actualizado) System.out.println("Usuario actualizado");
            return actualizado;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteUser(int userId) {
        String sql = "DELETE FROM users WHERE user_id=?";

        try(PreparedStatement ps = conexion.prepareStatement(sql)){
            ps.setInt(1, userId);

            boolean eliminado = ps.executeUpdate() > 0;
            if (eliminado) System.out.println("Usuario eliminado");
            return eliminado;
        } catch(Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Users> getAllUsers() {
        List<Users> users = new ArrayList<>();
        String sql = "SELECT user_id, username, password, role, is_active, created_at, updated_at, last_login, employee_id FROM users";

        try(PreparedStatement ps = conexion.prepareStatement(sql)){
            ResultSet rs = ps.executeQuery();

            while(rs.next()) {
                Users u = new Users(
                        rs.getInt("user_id"),
                        rs.getString("username"),
                        rs.getString("password"),
                        rs.getString("role"),
                        rs.getInt("is_active"),
                        rs.getString("created_at"),
                        rs.getString("updated_at"),
                        rs.getString("last_login"),
                        rs.getInt(("employee_id"))
                );
                users.add(u);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return users;
    }

    public Users login(String username, String password) {
        // La contraseña no se compara en SQL: se busca al usuario activo y se verifica su hash BCrypt
        String sql = "SELECT user_id, username, password, role, is_active, created_at, updated_at, last_login, employee_id FROM users WHERE username = ? AND is_active = 1";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && PasswordHasher.verify(password, rs.getString("password"))) {
                    return new Users(
                            rs.getInt("user_id"),
                            rs.getString("username"),
                            rs.getString("password"),
                            rs.getString("role"),
                            rs.getInt("is_active"),
                            rs.getString("created_at"),
                            rs.getString("updated_at"),
                            rs.getString("last_login"),
                            rs.getInt(("employee_id"))
                    );
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return null;
    }

    public void updateLastLogin(int userId) {
        String sql = "UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE user_id = ?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /**
     * Valor que se guarda en users.password: cifra la contraseña si viene en texto plano.
     * Si ya es un hash (al editar un usuario sin cambiarle la contraseña) se deja igual para no cifrarlo dos veces.
     */
    private String toStoredPassword(String password) {
        return PasswordHasher.isHashed(password) ? password : PasswordHasher.hash(password);
    }

}