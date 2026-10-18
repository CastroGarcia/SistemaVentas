package com.itsm.sistemaventas.DAO;

import com.itsm.sistemaventas.model.Customers;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class CustomersDAO {
    private static final String COLUMNS =
            "customer_id, first_name, last_name, email, phone, address, registration_date, is_active, updated_at";

    private final Connection conexion;

    public CustomersDAO(Connection conexion) {
        this.conexion = conexion;
    }

    public boolean registerCustomer(Customers c) {
        String sql = "INSERT INTO customers (first_name, last_name, email, phone, address, registration_date, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, c.getFirst_name());
            ps.setString(2, c.getLast_name());
            ps.setString(3, c.getEmail());
            ps.setString(4, c.getPhone());
            ps.setString(5, c.getAddress());
            ps.setString(6, c.getRegistration_date());
            ps.setInt(7, c.getIs_active());

            ps.executeUpdate();
            System.out.println("Cliente registrado");
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<Customers> searchCustomer(int customerId) {
        List<Customers> customers = new ArrayList<>();
        String sql = "SELECT " + COLUMNS + " FROM customers WHERE customer_id = ?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    customers.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return customers;
    }

    public boolean updateCustomer(Customers c) {
        String sql = "UPDATE customers SET first_name=?, last_name=?, email=?, phone=?, address=?, "
                + "registration_date=?, is_active=? WHERE customer_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, c.getFirst_name());
            ps.setString(2, c.getLast_name());
            ps.setString(3, c.getEmail());
            ps.setString(4, c.getPhone());
            ps.setString(5, c.getAddress());
            ps.setString(6, c.getRegistration_date());
            ps.setInt(7, c.getIs_active());
            ps.setInt(8, c.getCustomer_id());

            boolean actualizado = ps.executeUpdate() > 0;
            if (actualizado) System.out.println("Cliente actualizado");
            return actualizado;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteCustomer(int customerId) {
        String sql = "DELETE FROM customers WHERE customer_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, customerId);

            boolean eliminado = ps.executeUpdate() > 0;
            if (eliminado) System.out.println("Cliente eliminado");
            return eliminado;
        } catch (SQLException e) {
            // Falla si el cliente tiene ventas (FK ON DELETE RESTRICT)
            e.printStackTrace();
            return false;
        }
    }

    public List<Customers> getAllCustomers() {
        List<Customers> customers = new ArrayList<>();
        String sql = "SELECT " + COLUMNS + " FROM customers";

        try (PreparedStatement ps = conexion.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                customers.add(mapRow(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return customers;
    }

    private Customers mapRow(ResultSet rs) throws SQLException {
        return new Customers(
                rs.getInt("customer_id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("address"),
                rs.getString("registration_date"),
                rs.getInt("is_active"),
                rs.getString("updated_at")
        );
    }
}
