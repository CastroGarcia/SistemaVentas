package com.itsm.sistemaventas.DAO;

import com.itsm.sistemaventas.model.SaleDetails;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Ojo: el stock de products y el total de sales los mantienen los triggers de la BD
 * (trg_sale_details_bi / ai / au / ad). Aquí NO se toca el stock ni el total.
 */
public class SaleDetailsDAO {
    private static final String SELECT =
            "SELECT sd.sale_detail_id, sd.sale_id, sd.product_id, sd.quantity, sd.unit_price, sd.updated_at, "
                    + "p.code AS product_code, p.name AS product_name "
                    + "FROM sale_details sd INNER JOIN products p ON p.product_id = sd.product_id";

    private final Connection conexion;

    public SaleDetailsDAO(Connection conexion) {
        this.conexion = conexion;
    }

    public boolean registerSaleDetail(SaleDetails d) {
        String sql = "INSERT INTO sale_details (sale_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, d.getSale_id());
            ps.setInt(2, d.getProduct_id());
            ps.setInt(3, d.getQuantity());
            ps.setBigDecimal(4, d.getUnit_price());

            ps.executeUpdate();
            System.out.println("Detalle de venta registrado");
            return true;

        } catch (SQLException e) {
            // Puede fallar por: venta/producto inexistente, producto repetido en la venta,
            // o "Stock insuficiente" (SIGNAL del trigger)
            e.printStackTrace();
            return false;
        }
    }

    public List<SaleDetails> searchSaleDetail(int saleDetailId) {
        List<SaleDetails> details = new ArrayList<>();
        String sql = SELECT + " WHERE sd.sale_detail_id = ?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, saleDetailId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    details.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return details;
    }

    /** Todos los detalles de una venta. */
    public List<SaleDetails> getDetailsBySale(int saleId) {
        List<SaleDetails> details = new ArrayList<>();
        String sql = SELECT + " WHERE sd.sale_id = ? ORDER BY sd.sale_detail_id";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    details.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return details;
    }

    /**
     * Solo cambia cantidad y precio. La venta y el producto NO se modifican porque el trigger de UPDATE
     * ajusta el stock usando únicamente NEW.product_id; cambiar de producto dejaría el inventario mal.
     */
    public boolean updateSaleDetail(SaleDetails d) {
        String sql = "UPDATE sale_details SET quantity=?, unit_price=? WHERE sale_detail_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, d.getQuantity());
            ps.setBigDecimal(2, d.getUnit_price());
            ps.setInt(3, d.getSale_detail_id());

            boolean actualizado = ps.executeUpdate() > 0;
            if (actualizado) System.out.println("Detalle de venta actualizado");
            return actualizado;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public boolean deleteSaleDetail(int saleDetailId) {
        String sql = "DELETE FROM sale_details WHERE sale_detail_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, saleDetailId);

            boolean eliminado = ps.executeUpdate() > 0;
            if (eliminado) System.out.println("Detalle de venta eliminado");
            return eliminado;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    public List<SaleDetails> getAllSaleDetails() {
        List<SaleDetails> details = new ArrayList<>();
        String sql = SELECT + " ORDER BY sd.sale_id, sd.sale_detail_id";

        try (PreparedStatement ps = conexion.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                details.add(mapRow(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return details;
    }

    private SaleDetails mapRow(ResultSet rs) throws SQLException {
        SaleDetails d = new SaleDetails(
                rs.getInt("sale_detail_id"),
                rs.getInt("sale_id"),
                rs.getInt("product_id"),
                rs.getInt("quantity"),
                rs.getBigDecimal("unit_price"),
                rs.getString("updated_at")
        );
        d.setProduct_code(rs.getString("product_code"));
        d.setProduct_name(rs.getString("product_name"));
        return d;
    }
}
