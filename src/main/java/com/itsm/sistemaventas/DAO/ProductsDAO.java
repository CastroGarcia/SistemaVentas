package com.itsm.sistemaventas.DAO;

import com.itsm.sistemaventas.model.Products;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ProductsDAO {
    // JOIN con categories para mostrar el nombre de la categoría en la tabla
    private static final String SELECT =
            "SELECT p.product_id, p.code, p.name, p.description, p.unit_price, p.stock, p.min_stock, "
                    + "p.category_id, p.is_active, p.created_at, p.updated_at, c.name AS category_name "
                    + "FROM products p INNER JOIN categories c ON c.category_id = p.category_id";

    private final Connection conexion;

    public ProductsDAO(Connection conexion) {
        this.conexion = conexion;
    }

    public boolean registerProduct(Products p) {
        String sql = "INSERT INTO products (code, name, description, unit_price, stock, min_stock, category_id, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, p.getCode());
            ps.setString(2, p.getName());
            ps.setString(3, p.getDescription());
            ps.setBigDecimal(4, p.getUnit_price());
            ps.setInt(5, p.getStock());
            ps.setInt(6, p.getMin_stock());
            ps.setInt(7, p.getCategory_id());
            ps.setInt(8, p.getIs_active());

            ps.executeUpdate();
            System.out.println("Producto registrado");
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Products> searchProduct(int productId) {
        List<Products> products = new ArrayList<>();
        String sql = SELECT + " WHERE p.product_id = ?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    products.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return products;
    }

    public boolean updateProduct(Products p) {
        String sql = "UPDATE products SET code=?, name=?, description=?, unit_price=?, stock=?, min_stock=?, "
                + "category_id=?, is_active=? WHERE product_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, p.getCode());
            ps.setString(2, p.getName());
            ps.setString(3, p.getDescription());
            ps.setBigDecimal(4, p.getUnit_price());
            ps.setInt(5, p.getStock());
            ps.setInt(6, p.getMin_stock());
            ps.setInt(7, p.getCategory_id());
            ps.setInt(8, p.getIs_active());
            ps.setInt(9, p.getProduct_id());

            boolean actualizado = ps.executeUpdate() > 0;
            if (actualizado) System.out.println("Producto actualizado");
            return actualizado;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteProduct(int productId) {
        String sql = "DELETE FROM products WHERE product_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, productId);

            boolean eliminado = ps.executeUpdate() > 0;
            if (eliminado) System.out.println("Producto eliminado");
            return eliminado;
        } catch (SQLException e) {
            // Falla si el producto ya aparece en alguna venta (FK ON DELETE RESTRICT)
            e.printStackTrace();
            return false;
        }
    }

    public List<Products> getAllProducts() {
        List<Products> products = new ArrayList<>();
        String sql = SELECT + " ORDER BY p.product_id";

        try (PreparedStatement ps = conexion.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                products.add(mapRow(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return products;
    }

    private Products mapRow(ResultSet rs) throws SQLException {
        Products p = new Products(
                rs.getInt("product_id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getBigDecimal("unit_price"),
                rs.getInt("stock"),
                rs.getInt("min_stock"),
                rs.getInt("category_id"),
                rs.getInt("is_active"),
                rs.getString("created_at"),
                rs.getString("updated_at")
        );
        p.setCategory_name(rs.getString("category_name"));
        return p;
    }
}
