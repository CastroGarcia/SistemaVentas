package com.itsm.sistemaventas.DAO;

import com.itsm.sistemaventas.model.SaleDetails;
import com.itsm.sistemaventas.model.Sales;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * El total de la venta lo recalculan los triggers de sale_details, y al pasar el status a
 * 'cancelled' el trigger trg_sales_au_cancel devuelve el stock. Por eso aquí ni se inserta
 * ni se actualiza el total.
 */
public class SalesDAO {
    private static final String SELECT =
            "SELECT s.sale_id, s.sale_date, s.customer_id, s.employee_id, s.total, s.status, s.payment_method, "
                    + "s.updated_at, CONCAT(c.first_name, ' ', c.last_name) AS customer_name, "
                    + "CONCAT(e.first_name, ' ', e.last_name) AS employee_name "
                    + "FROM sales s "
                    + "INNER JOIN customers c ON c.customer_id = s.customer_id "
                    + "INNER JOIN employees e ON e.employee_id = s.employee_id";

    private final Connection conexion;

    public SalesDAO(Connection conexion) {
        this.conexion = conexion;
    }

    /** Registra la venta (vacía, total 0). Devuelve el sale_id generado, o -1 si falló. */
    public int registerSale(Sales s) {
        String sql = "INSERT INTO sales (customer_id, employee_id, status, payment_method) VALUES (?, ?, ?, ?)";

        try (PreparedStatement ps = conexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, s.getCustomer_id());
            ps.setInt(2, s.getEmployee_id());
            ps.setString(3, s.getStatus());
            ps.setString(4, s.getPayment_method());

            ps.executeUpdate();
            System.out.println("Venta registrada");

            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    // ---------------------- Ventas simultáneas ----------------------

    /** Nivel de aislamiento por defecto de una venta (ver la comparación en tools/ConcurrencyDemo). */
    public static final int DEFAULT_ISOLATION = Connection.TRANSACTION_READ_COMMITTED;

    private static final int MAX_ATTEMPTS = 3;          // intentos totales si MySQL aborta la venta por un deadlock
    private static final int LOCK_WAIT_SECONDS = 10;    // lo máximo que un cajero espera por una fila bloqueada
    public static final int ER_LOCK_WAIT_TIMEOUT = 1205;
    public static final int ER_LOCK_DEADLOCK = 1213;

    /** true si MySQL abortó la transacción por un deadlock (vale la pena reintentarla). */
    public static boolean isDeadlock(SQLException e) {
        return e.getErrorCode() == ER_LOCK_DEADLOCK || "40001".equals(e.getSQLState());
    }

    /** true si la venta esperó demasiado a que otro cajero soltara una fila. */
    public static boolean isLockTimeout(SQLException e) {
        return e.getErrorCode() == ER_LOCK_WAIT_TIMEOUT;
    }

    /** Registra una venta completa con el nivel de aislamiento por defecto (READ COMMITTED). */
    public int registerSaleWithDetails(Sales sale, List<SaleDetails> details) throws SQLException {
        return registerSaleWithDetails(sale, details, DEFAULT_ISOLATION);
    }

    /**
     * Registra una venta completa (encabezado + todos sus detalles) en UNA sola transacción, pensada para
     * que varios cajeros vendan al mismo tiempo sin dejar el inventario inconsistente.
     * <ul>
     *   <li><b>Una conexión por venta</b>: cada cajero trabaja en su propia transacción.</li>
     *   <li><b>Bloqueo de filas</b>: el trigger trg_sale_details_bi bloquea el producto (SELECT ... FOR UPDATE).
     *       Si otro cajero está vendiendo el mismo producto, este espera su COMMIT/ROLLBACK y valida con el stock real.</li>
     *   <li><b>Actualización atómica</b>: el trigger trg_sale_details_ai hace stock = stock - cantidad.</li>
     *   <li><b>Orden fijo de bloqueo</b>: los renglones se insertan ordenados por product_id, así dos ventas con
     *       los mismos productos en distinto orden no se bloquean entre sí (deadlock).</li>
     *   <li><b>Reintento</b>: si aun así MySQL aborta la venta por un deadlock, se reintenta (hasta 3 veces).</li>
     *   <li><b>Espera acotada</b>: innodb_lock_wait_timeout de la sesión = 10 s; después falla con error 1205.</li>
     * </ul>
     * Si cualquier paso falla se hace ROLLBACK: no queda ni la venta, ni sus detalles, ni descuentos de stock a medias.
     * A diferencia de registerSale / registerSaleDetail, este método NO se traga las excepciones: las relanza
     * (después del rollback) para que la pantalla muestre el motivo real del fallo.
     *
     * @param isolationLevel una de las constantes Connection.TRANSACTION_* (READ_UNCOMMITTED, READ_COMMITTED,
     *                       REPEATABLE_READ, SERIALIZABLE)
     * @return el sale_id de la venta registrada
     * @throws SQLException si la venta no se pudo registrar; en ese caso la BD quedó sin cambios
     */
    public int registerSaleWithDetails(Sales sale, List<SaleDetails> details, int isolationLevel) throws SQLException {
        if (details == null || details.isEmpty()) {
            throw new SQLException("La venta no tiene productos.");
        }

        List<SaleDetails> ordered = new ArrayList<>(details);
        ordered.sort(Comparator.comparingInt(SaleDetails::getProduct_id));

        for (int attempt = 1; ; attempt++) {
            try {
                return saveSaleOnce(sale, ordered, isolationLevel);
            } catch (SQLException e) {
                if (!isDeadlock(e) || attempt >= MAX_ATTEMPTS) throw e;

                System.out.println("DEADLOCK: MySQL abortó la venta, reintento " + attempt + " de " + (MAX_ATTEMPTS - 1));
                try {
                    Thread.sleep(ThreadLocalRandom.current().nextLong(20, 80) * attempt);   // espera aleatoria
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    /** Un intento de venta: BEGIN, INSERT venta, INSERT detalles, COMMIT (o ROLLBACK si algo falla). */
    private int saveSaleOnce(Sales sale, List<SaleDetails> details, int isolationLevel) throws SQLException {
        String insertSale = "INSERT INTO sales (customer_id, employee_id, status, payment_method) VALUES (?, ?, ?, ?)";
        String insertDetail = "INSERT INTO sale_details (sale_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";

        boolean autoCommit = conexion.getAutoCommit();
        int previousIsolation = conexion.getTransactionIsolation();
        SaleDetails current = null;   // renglón que se está insertando, para indicar cuál falló

        try {
            conexion.setAutoCommit(false);                       // inicia la transacción
            conexion.setTransactionIsolation(isolationLevel);    // nivel configurable
            try (Statement st = conexion.createStatement()) {
                st.execute("SET SESSION innodb_lock_wait_timeout = " + LOCK_WAIT_SECONDS);
            }

            // 1. Encabezado
            int saleId;
            try (PreparedStatement ps = conexion.prepareStatement(insertSale, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, sale.getCustomer_id());
                ps.setInt(2, sale.getEmployee_id());
                ps.setString(3, sale.getStatus());
                ps.setString(4, sale.getPayment_method());
                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("No se obtuvo el ID de la venta.");
                    saleId = keys.getInt(1);
                }
            }

            // 2. Detalles (los triggers bloquean el producto, validan y descuentan el stock y recalculan el total)
            try (PreparedStatement ps = conexion.prepareStatement(insertDetail)) {
                for (SaleDetails d : details) {
                    current = d;
                    ps.setInt(1, saleId);
                    ps.setInt(2, d.getProduct_id());
                    ps.setInt(3, d.getQuantity());
                    ps.setBigDecimal(4, d.getUnit_price());
                    ps.executeUpdate();
                }
                current = null;
            }

            // 3. Todo salió bien: se confirma (aquí se sueltan los bloqueos)
            conexion.commit();
            System.out.println("Venta #" + saleId + " registrada con " + details.size() + " producto(s)");
            return saleId;

        } catch (SQLException e) {
            // Algo falló: se deshace TODO lo hecho desde setAutoCommit(false) y se sueltan los bloqueos
            try {
                conexion.rollback();
                System.out.println("ROLLBACK: la venta no se registró");
            } catch (SQLException ex) {
                e.addSuppressed(ex);
            }

            if (current != null) {
                // Se agrega qué producto falló (el mensaje del trigger no lo incluye); se conserva el código de error
                throw new SQLException(e.getMessage() + ": " + current.getProduct_code() + " – "
                        + current.getProduct_name(), e.getSQLState(), e.getErrorCode(), e);
            }
            throw e;

        } finally {
            try {
                conexion.setTransactionIsolation(previousIsolation);
                conexion.setAutoCommit(autoCommit);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public List<Sales> searchSale(int saleId) {
        List<Sales> sales = new ArrayList<>();
        String sql = SELECT + " WHERE s.sale_id = ?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, saleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sales.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return sales;
    }

    /** Cambia cliente, empleado, estado y forma de pago. Si pasa a 'cancelled', el trigger devuelve el stock. */
    public boolean updateSale(Sales s) {
        String sql = "UPDATE sales SET customer_id=?, employee_id=?, status=?, payment_method=? WHERE sale_id=?";

        try (PreparedStatement ps = conexion.prepareStatement(sql)) {
            ps.setInt(1, s.getCustomer_id());
            ps.setInt(2, s.getEmployee_id());
            ps.setString(3, s.getStatus());
            ps.setString(4, s.getPayment_method());
            ps.setInt(5, s.getSale_id());

            boolean actualizado = ps.executeUpdate() > 0;
            if (actualizado) System.out.println("Venta actualizada");
            return actualizado;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Elimina la venta y sus detalles en una sola transacción.
     * <p>
     * Ojo: el ON DELETE CASCADE de MySQL NO dispara los triggers de sale_details, así que si solo se
     * borrara la venta el stock no se devolvería. Por eso, si la venta NO está cancelada, primero se
     * borran los detalles a mano (el trigger devuelve el stock). Si ya estaba cancelada, el stock se
     * devolvió al cancelarla y borrar los detalles lo devolvería otra vez, así que se deja al CASCADE.
     */
    public boolean deleteSale(int saleId) {
        boolean autoCommit = true;
        try {
            autoCommit = conexion.getAutoCommit();
            conexion.setAutoCommit(false);

            String status;
            try (PreparedStatement ps = conexion.prepareStatement(
                    "SELECT status FROM sales WHERE sale_id = ? FOR UPDATE")) {
                ps.setInt(1, saleId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        conexion.rollback();
                        return false;
                    }
                    status = rs.getString("status");
                }
            }

            if (!Sales.CANCELLED.equals(status)) {
                try (PreparedStatement ps = conexion.prepareStatement("DELETE FROM sale_details WHERE sale_id = ?")) {
                    ps.setInt(1, saleId);
                    ps.executeUpdate();
                }
            }

            boolean eliminado;
            try (PreparedStatement ps = conexion.prepareStatement("DELETE FROM sales WHERE sale_id = ?")) {
                ps.setInt(1, saleId);
                eliminado = ps.executeUpdate() > 0;
            }

            conexion.commit();
            if (eliminado) System.out.println("Venta eliminada");
            return eliminado;

        } catch (SQLException e) {
            e.printStackTrace();
            try {
                conexion.rollback();
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
            return false;
        } finally {
            try {
                conexion.setAutoCommit(autoCommit);
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    public List<Sales> getAllSales() {
        List<Sales> sales = new ArrayList<>();
        String sql = SELECT + " ORDER BY s.sale_date DESC, s.sale_id DESC";

        try (PreparedStatement ps = conexion.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                sales.add(mapRow(rs));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return sales;
    }

    private Sales mapRow(ResultSet rs) throws SQLException {
        Sales s = new Sales(
                rs.getInt("sale_id"),
                rs.getString("sale_date"),
                rs.getInt("customer_id"),
                rs.getInt("employee_id"),
                rs.getBigDecimal("total"),
                rs.getString("status"),
                rs.getString("payment_method"),
                rs.getString("updated_at")
        );
        s.setCustomer_name(rs.getString("customer_name"));
        s.setEmployee_name(rs.getString("employee_name"));
        return s;
    }
}
