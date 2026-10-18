package com.itsm.sistemaventas.DAO;

import com.itsm.sistemaventas.model.Employees;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class EmployeesDAO {
    private static final String COLUMNS =
            "employee_id, first_name, last_name, position, phone, email, hire_date, salary, is_active, updated_at";

    private final Connection conexion;

    public EmployeesDAO(Connection conexion) {
        this.conexion = conexion;
    }

    public boolean registerEmployee(Employees e) {
        String sql = "INSERT INTO employees (first_name, last_name, position, phone, email, hire_date, salary, is_active) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, e.getFirst_name());
            ps.setString(2, e.getLast_name());
            ps.setString(3, e.getPosition());
            ps.setString(4, e.getPhone());
            ps.setString(5, e.getEmail());
            ps.setString(6, e.getHire_date());
            ps.setBigDecimal(7, e.getSalary());
            ps.setInt(8, e.getIs_active());

            ps.executeUpdate();
            System.out.println("Empleado registrado");
            return true;

        } catch (SQLException ex) {
            ex.printStackTrace();
            return false;
        }
    }

    public List<Employees> searchEmployee(int employeeId) {
        List<Employees> employees = new ArrayList<>();
        String sql = "SELECT " + COLUMNS + " FROM employees WHERE employee_id = ?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, employeeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    employees.add(mapRow(rs));
                }
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }

        return employees;
    }

    public boolean updateEmployee(Employees e) {
        String sql = "UPDATE employees SET first_name=?, last_name=?, position=?, phone=?, email=?, "
                + "hire_date=?, salary=?, is_active=? WHERE employee_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setString(1, e.getFirst_name());
            ps.setString(2, e.getLast_name());
            ps.setString(3, e.getPosition());
            ps.setString(4, e.getPhone());
            ps.setString(5, e.getEmail());
            ps.setString(6, e.getHire_date());
            ps.setBigDecimal(7, e.getSalary());
            ps.setInt(8, e.getIs_active());
            ps.setInt(9, e.getEmployee_id());

            boolean actualizado = ps.executeUpdate() > 0;
            if (actualizado) System.out.println("Empleado actualizado");
            return actualizado;

        } catch (SQLException ex) {
            ex.printStackTrace();
            return false;
        }
    }

    public boolean deleteEmployee(int employeeId) {
        String sql = "DELETE FROM employees WHERE employee_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, employeeId);

            boolean eliminado = ps.executeUpdate() > 0;
            if (eliminado) System.out.println("Empleado eliminado");
            return eliminado;
        } catch (SQLException ex) {
            // Falla si el empleado tiene usuario o ventas (FK ON DELETE RESTRICT)
            ex.printStackTrace();
            return false;
        }
    }

    public List<Employees> getAllEmployees() {
        List<Employees> employees = new ArrayList<>();
        String sql = "SELECT " + COLUMNS + " FROM employees";

        try (PreparedStatement ps = conexion.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                employees.add(mapRow(rs));
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }

        return employees;
    }

    /**
     * Solo id, nombre, puesto y estado (sin salario ni contacto). Es lo único que pueden leer los roles
     * vendedor y consulta (permiso por columna en la BD) y alcanza para los combos de empleado de Ventas.
     */
    public List<Employees> getBasicEmployees() {
        List<Employees> employees = new ArrayList<>();
        String sql = "SELECT employee_id, first_name, last_name, position, is_active "
                + "FROM employees ORDER BY first_name, last_name";

        try (PreparedStatement ps = conexion.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                employees.add(new Employees(
                        rs.getInt("employee_id"),
                        rs.getString("first_name"),
                        rs.getString("last_name"),
                        rs.getString("position"),
                        null,    // phone
                        null,          // email
                        "",            // hire_date
                        null,          // salary
                        rs.getInt("is_active"),
                        ""       // updated_at
                ));
            }
        } catch (SQLException ex) {
            ex.printStackTrace();
        }

        return employees;
    }

    private Employees mapRow(ResultSet rs) throws SQLException {
        return new Employees(
                rs.getInt("employee_id"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("position"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("hire_date"),
                rs.getBigDecimal("salary"),
                rs.getInt("is_active"),
                rs.getString("updated_at")
        );
    }
}
