package com.itsm.sistemaventas.DAO;

import com.itsm.sistemaventas.model.Categories;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CategoriesDAO {
    private static final String COLUMNS = "category_id, name, description, is_active, created_at, updated_at";

    private final Connection conexion;

    public CategoriesDAO(Connection conexion) {
        this.conexion = conexion;
    }

    public boolean registerCategory(Categories c) {
        String sql = "INSERT INTO categories (name, description, is_active) VALUES (?, ?, ?)";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setString(2, c.getDescription());
            ps.setInt(3, c.getIs_active());

            ps.executeUpdate();
            System.out.println("Categoría registrada");
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Categories> searchCategory(int categoryId) {
        List<Categories> categories = new ArrayList<>();
        String sql = "SELECT " + COLUMNS + " FROM categories WHERE category_id = ?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    categories.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return categories;
    }

    public boolean updateCategory(Categories c) {
        String sql = "UPDATE categories SET name=?, description=?, is_active=? WHERE category_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setString(2, c.getDescription());
            ps.setInt(3, c.getIs_active());
            ps.setInt(4, c.getCategory_id());

            boolean actualizado = ps.executeUpdate() > 0;
            if (actualizado) System.out.println("Categoría actualizada");
            return actualizado;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteCategory(int categoryId) {
        String sql = "DELETE FROM categories WHERE category_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, categoryId);

            boolean eliminado = ps.executeUpdate() > 0;
            if (eliminado) System.out.println("Categoría eliminada");
            return eliminado;
        } catch (SQLException e) {
            // Falla si la categoría tiene productos (FK ON DELETE RESTRICT)
            e.printStackTrace();
            return false;
        }
    }

    public List<Categories> getAllCategories() {
        List<Categories> categories = new ArrayList<>();
        String sql = "SELECT " + COLUMNS + " FROM categories ORDER BY name";

        try (PreparedStatement ps = conexion.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                categories.add(mapRow(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return categories;
    }

    private Categories mapRow(ResultSet rs) throws SQLException {
        return new Categories(
                rs.getInt("category_id"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getInt("is_active"),
                rs.getString("created_at"),
                rs.getString("updated_at")
        );
    }
}
