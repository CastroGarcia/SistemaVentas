package com.itsm.sistemaventas.tools;

import com.itsm.sistemaventas.DAO.SalesDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.model.SaleDetails;
import com.itsm.sistemaventas.model.Sales;
import com.itsm.sistemaventas.security.Session;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAccumulator;
import java.util.function.Function;

/**
 * Pruebas de VENTAS SIMULTÁNEAS (nivel medio). Es una herramienta de consola, no una pantalla.
 * <p>
 * Crea un producto de prueba (TEST-CONC), lo vende desde varios "cajeros" (hilos con su propia conexión y su
 * propia transacción) y al terminar borra el producto y las ventas de prueba. No toca tus productos reales.
 * Las filas que deja en activity_logs llevan app_user = 'concurrency-demo' para identificarlas.
 * <p>
 * Pruebas (sin argumentos se ejecutan todas; o indica cuáles):
 * <ul>
 *   <li><b>last</b>      · el último producto con varios cajeros, usando el flujo real (SalesDAO + triggers).</li>
 *   <li><b>race</b>      · condición de carrera: SIN protección vs. bloqueo FOR UPDATE vs. UPDATE atómico.</li>
 *   <li><b>isolation</b> · la misma venta simultánea con cada nivel de aislamiento.</li>
 *   <li><b>reads</b>     · lecturas inconsistentes (sucia y no repetible) en cada nivel de aislamiento.</li>
 * </ul>
 * Requisito: haber ejecutado ss-concurrency.sql. Ejecutar la clase (main) desde el IDE, p. ej. con el argumento "race".
 */
public final class ConcurrencyDemo {

    private static final String APP_USER = "concurrency-demo";
    private static final String TEST_CODE = "TEST-CONC";

    private static final int[] LEVELS = {
            Connection.TRANSACTION_READ_UNCOMMITTED, Connection.TRANSACTION_READ_COMMITTED,
            Connection.TRANSACTION_REPEATABLE_READ, Connection.TRANSACTION_SERIALIZABLE};
    private static final String[] LEVEL_NAMES = {
            "READ UNCOMMITTED", "READ COMMITTED", "REPEATABLE READ", "SERIALIZABLE"};

    /** Lo que hace un cajero. Devuelve un texto si la venta salió bien; lanza excepción si fue rechazada. */
    @FunctionalInterface
    private interface Worker {
        String run(Connection con, int cashier) throws Exception;
    }

    private record Result(int ok, int rejected, long millis, List<String> messages) {}

    private record Reading(String text, boolean anomaly) {}

    private final Connection admin;   // conexión de apoyo (preparar datos y consultar resultados)
    private int customerId;
    private int employeeId;
    private int productId;
    private int passed = 0;
    private int failed = 0;

    private ConcurrencyDemo(Connection admin) {
        this.admin = admin;
    }

    public static void main(String[] args) {
        Set<String> chosen = new HashSet<>(args.length == 0
                ? Arrays.asList("last", "race", "isolation", "reads") : Arrays.asList(args));

        Session.start(0, 0, APP_USER, "admin");
        try (Connection admin = ConexionDB.getConnection()) {
            new ConcurrencyDemo(admin).run(chosen);
        } catch (Exception e) {
            System.out.println("No se pudo ejecutar la prueba: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void run(Set<String> chosen) throws Exception {
        setup();
        try {
            if (chosen.contains("last")) lastUnitTest();
            if (chosen.contains("race")) raceConditionTest();
            if (chosen.contains("isolation")) isolationSalesTest();
            if (chosen.contains("reads")) inconsistentReadsTest();
        } finally {
            cleanup();
            System.out.println("\n" + "=".repeat(78));
            System.out.printf("RESUMEN: %d comprobaciones correctas, %d con error%n", passed, failed);
            System.out.println("Producto y ventas de prueba eliminados. Los registros de activity_logs "
                    + "con app_user = '" + APP_USER + "' son de esta prueba.");
        }
    }

    // =====================================================================
    //  PRUEBA 1 · Último producto disponible (flujo real de la aplicación)
    // =====================================================================

    /**
     * Varios cajeros (rol vendedor, igual que en producción) venden la última(s) pieza(s) al mismo tiempo con
     * SalesDAO.registerSaleWithDetails. Debe vender exactamente las piezas que existen: ni una más.
     */
    private void lastUnitTest() throws Exception {
        banner("PRUEBA 1 · Venta del último producto con varios cajeros (SalesDAO + triggers)");
        useRole("seller");
        runLastUnit(1, 5);
        runLastUnit(3, 8);
    }

    private void runLastUnit(int stock, int cashiers) throws Exception {
        resetScenario(stock);
        System.out.printf("%n▶ Stock inicial: %d · cajeros simultáneos: %d (cada uno intenta vender 1 pieza)%n",
                stock, cashiers);

        Result r = runConcurrently(cashiers, (con, id) -> {
            int saleId = new SalesDAO(con).registerSaleWithDetails(newSale(), List.of(newDetail(1)));
            return "venta #" + saleId;
        });
        printOutcome(r);

        int expected = Math.min(stock, cashiers);
        int finalStock = stock();
        int sold = soldQuantity();
        System.out.printf("  Stock final: %d · piezas vendidas registradas en sale_details: %d%n", finalStock, sold);

        check("se aceptaron exactamente " + expected + " venta(s)", r.ok() == expected);
        check("stock final = " + (stock - expected) + " y nunca negativo",
                finalStock == stock - expected && finalStock >= 0);
        check("piezas vendidas = piezas descontadas del inventario", sold == stock - finalStock);
    }

    // =====================================================================
    //  PRUEBA 2 · Condición de carrera: sin protección vs. bloqueo vs. atómico
    // =====================================================================

    /**
     * Mismo escenario (stock = 1, 5 cajeros) resuelto de tres maneras. La primera es el error clásico
     * "leer y luego escribir" y DEBE fallar (eso es lo que se demuestra); las otras dos son correctas.
     */
    private void raceConditionTest() throws Exception {
        banner("PRUEBA 2 · Condición de carrera (stock = 1, 5 cajeros a la vez)");
        useRole("admin");   // las estrategias manuales necesitan UPDATE sobre products
        int cashiers = 5;

        List<String[]> rows = new ArrayList<>();

        // A) SIN protección: lee el stock, espera a que todos lo lean y escribe el valor que calculó en Java
        runStrategy("SIN protección (leer y luego escribir)", cashiers, false, rows, mid -> (con, id) -> {
            con.setAutoCommit(false);
            int seen = readStock(con, false);
            mid.await(30, TimeUnit.SECONDS);   // fuerza que todos lean ANTES de que alguien escriba
            if (seen < 1) {
                con.rollback();
                throw new SQLException("Stock insuficiente");
            }
            update(con, "UPDATE products SET stock = ? WHERE product_id = ?", seen - 1);
            con.commit();
            return "vendió (había leído stock " + seen + ")";
        });

        // B) BLOQUEO DE REGISTRO: SELECT ... FOR UPDATE bloquea la fila hasta el COMMIT
        runStrategy("Bloqueo de fila (SELECT ... FOR UPDATE)", cashiers, true, rows, mid -> (con, id) -> {
            con.setAutoCommit(false);
            int seen = readStock(con, true);   // los demás cajeros esperan aquí
            if (seen < 1) {
                con.rollback();
                throw new SQLException("Stock insuficiente (leyó " + seen + ")");
            }
            update(con, "UPDATE products SET stock = stock - 1 WHERE product_id = ?");
            con.commit();
            return "vendió (leyó stock " + seen + " con la fila bloqueada)";
        });

        // C) ACTUALIZACIÓN ATÓMICA: una sola sentencia que valida y descuenta a la vez
        runStrategy("Actualización atómica (UPDATE ... WHERE stock >= 1)", cashiers, true, rows, mid -> (con, id) -> {
            int affected = update(con, "UPDATE products SET stock = stock - 1 WHERE product_id = ? AND stock >= 1");
            if (affected == 0) throw new SQLException("Stock insuficiente (el UPDATE no afectó ninguna fila)");
            return "vendió";
        });

        System.out.printf("%n%-55s | %-9s | %-5s | %s%n", "Estrategia", "Aceptadas", "Stock", "Resultado");
        System.out.println("-".repeat(100));
        for (String[] row : rows) System.out.printf("%-55s | %-9s | %-5s | %s%n", (Object[]) row);
        System.out.println("\n(El flujo real de la aplicación usa bloqueo de fila + UPDATE atómico + CHECK stock >= 0: ver PRUEBA 1.)");
    }

    private void runStrategy(String name, int cashiers, boolean expectConsistent, List<String[]> rows,
                             Function<CyclicBarrier, Worker> workerFactory) throws Exception {
        resetScenario(1);
        System.out.printf("%n▶ %s%n", name);
        Result r = runConcurrently(cashiers, workerFactory.apply(new CyclicBarrier(cashiers)));
        printOutcome(r);

        int finalStock = stock();
        boolean consistent = r.ok() <= 1 && finalStock == 1 - r.ok() && finalStock >= 0;
        String verdict = consistent
                ? "CONSISTENTE"
                : "INCONSISTENTE: se vendieron " + r.ok() + " piezas con stock 1 (stock final " + finalStock + ")";
        rows.add(new String[]{name, String.valueOf(r.ok()), String.valueOf(finalStock), verdict});

        check(expectConsistent ? name + " → deja el inventario consistente"
                        : name + " → provoca la condición de carrera (era lo esperado)",
                consistent == expectConsistent);
    }

    // =====================================================================
    //  PRUEBA 3 · La misma venta simultánea con cada nivel de aislamiento
    // =====================================================================

    /** Stock = 3 y 6 cajeros: con cualquier nivel deben aceptarse exactamente 3 ventas. Se compara el tiempo. */
    private void isolationSalesTest() throws Exception {
        banner("PRUEBA 3 · Ventas simultáneas con cada nivel de aislamiento (stock = 3, 6 cajeros)");
        useRole("seller");

        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < LEVELS.length; i++) {
            final int level = LEVELS[i];
            resetScenario(3);
            System.out.printf("%n▶ %s%n", LEVEL_NAMES[i]);

            Result r = runConcurrently(6, (con, id) -> {
                int saleId = new SalesDAO(con).registerSaleWithDetails(newSale(), List.of(newDetail(1)), level);
                return "venta #" + saleId;
            });
            printOutcome(r);

            int finalStock = stock();
            boolean consistent = r.ok() == 3 && finalStock == 0;
            rows.add(new String[]{LEVEL_NAMES[i], String.valueOf(r.ok()), String.valueOf(r.rejected()),
                    String.valueOf(finalStock), r.millis() + " ms", consistent ? "CONSISTENTE" : "INCONSISTENTE"});
            check(LEVEL_NAMES[i] + " → 3 ventas aceptadas y stock final 0", consistent);
        }

        System.out.printf("%n%-17s | %-9s | %-10s | %-5s | %-9s | %s%n",
                "Nivel", "Aceptadas", "Rechazadas", "Stock", "Más lento", "Resultado");
        System.out.println("-".repeat(80));
        for (String[] row : rows) System.out.printf("%-17s | %-9s | %-10s | %-5s | %-9s | %s%n", (Object[]) row);
        System.out.println("\nCon el bloqueo FOR UPDATE del trigger la venta es correcta en todos los niveles; "
                + "el nivel cambia lo que ven las LECTURAS (PRUEBA 4) y el costo en espera/bloqueos.");
    }

    // =====================================================================
    //  PRUEBA 4 · Lecturas inconsistentes según el nivel de aislamiento
    // =====================================================================

    /**
     * Dos conexiones: A modifica el stock y B lo lee, en cada nivel de aislamiento.
     * Lectura sucia: B ve un cambio de A que todavía no tiene COMMIT.
     * Lectura no repetible: B lee dos veces el mismo dato dentro de su transacción y obtiene valores distintos.
     * (En SERIALIZABLE la conexión que choca espera el bloqueo; aquí se limita a 2 s y se reporta "BLOQUEADO".)
     */
    private void inconsistentReadsTest() throws Exception {
        banner("PRUEBA 4 · Lecturas inconsistentes por nivel de aislamiento");
        useRole("admin");

        System.out.printf("%n%-17s | %-52s | %s%n", "Nivel", "Lectura sucia (A sin COMMIT, B lee)",
                "Lectura no repetible (B lee 2 veces, A confirma en medio)");
        System.out.println("-".repeat(135));

        boolean dirtyAsExpected = true;
        boolean nonRepeatableAsExpected = true;
        for (int i = 0; i < LEVELS.length; i++) {
            Reading dirty = dirtyRead(LEVELS[i]);
            Reading nonRepeatable = nonRepeatableRead(LEVELS[i]);
            System.out.printf("%-17s | %-52s | %s%n", LEVEL_NAMES[i], dirty.text(), nonRepeatable.text());

            // Según el estándar y MySQL: sucia solo en READ UNCOMMITTED; no repetible en READ UNCOMMITTED y READ COMMITTED
            dirtyAsExpected &= dirty.anomaly() == (LEVELS[i] == Connection.TRANSACTION_READ_UNCOMMITTED);
            nonRepeatableAsExpected &= nonRepeatable.anomaly()
                    == (LEVELS[i] == Connection.TRANSACTION_READ_UNCOMMITTED
                    || LEVELS[i] == Connection.TRANSACTION_READ_COMMITTED);
        }
        System.out.println();
        check("lectura sucia solo en READ UNCOMMITTED", dirtyAsExpected);
        check("lectura no repetible solo en READ UNCOMMITTED y READ COMMITTED", nonRepeatableAsExpected);
    }

    private Reading dirtyRead(int level) throws SQLException {
        setStock(10);
        try (Connection a = ConexionDB.getConnection(); Connection b = ConexionDB.getConnection()) {
            a.setAutoCommit(false);
            update(a, "UPDATE products SET stock = 99 WHERE product_id = ?");   // A cambia y NO confirma

            b.setAutoCommit(false);
            b.setTransactionIsolation(level);
            setLockTimeout(b, 2);
            Reading reading;
            try {
                int seen = readStock(b, false);
                reading = seen == 99
                        ? new Reading("LECTURA SUCIA: vio 99 sin que A confirmara", true)
                        : new Reading("sin lectura sucia (vio " + seen + ")", false);
            } catch (SQLException e) {
                if (!SalesDAO.isLockTimeout(e)) throw e;
                reading = new Reading("BLOQUEADO: B espera el COMMIT/ROLLBACK de A", false);
            }
            b.rollback();
            a.rollback();
            return reading;
        } finally {
            setStock(10);
        }
    }

    private Reading nonRepeatableRead(int level) throws SQLException {
        setStock(10);
        try (Connection a = ConexionDB.getConnection(); Connection b = ConexionDB.getConnection()) {
            b.setAutoCommit(false);
            b.setTransactionIsolation(level);
            int first = readStock(b, false);

            a.setAutoCommit(true);
            setLockTimeout(a, 2);
            boolean aBlocked = false;
            try {
                update(a, "UPDATE products SET stock = 5 WHERE product_id = ?");   // A confirma mientras B sigue en su transacción
            } catch (SQLException e) {
                if (!SalesDAO.isLockTimeout(e)) throw e;
                aBlocked = true;   // SERIALIZABLE: B tiene la fila bloqueada para lectura
            }

            int second = readStock(b, false);
            b.rollback();

            if (first != second) {
                return new Reading("LECTURA NO REPETIBLE: " + first + " → " + second, true);
            }
            return new Reading("repetible (" + first + " → " + second + ")"
                    + (aBlocked ? "; A quedó BLOQUEADO por B" : ""), false);
        } finally {
            setStock(10);
        }
    }

    // =====================================================================
    //  Motor de concurrencia
    // =====================================================================

    /**
     * Lanza N cajeros. Cada uno abre SU conexión, espera en una barrera (para arrancar todos a la vez) y ejecuta
     * el trabajo. Las excepciones del trabajo cuentan como venta rechazada.
     */
    private Result runConcurrently(int cashiers, Worker worker) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(cashiers);
        CyclicBarrier start = new CyclicBarrier(cashiers);
        LongAccumulator slowest = new LongAccumulator(Math::max, 0);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 1; i <= cashiers; i++) {
                final int cashier = i;
                futures.add(pool.submit(() -> {
                    try (Connection con = ConexionDB.getConnection()) {
                        start.await(60, TimeUnit.SECONDS);
                        long t0 = System.nanoTime();
                        try {
                            String detail = worker.run(con, cashier);
                            return "OK|Cajero " + cashier + ": " + detail;
                        } catch (Exception e) {
                            return "NO|Cajero " + cashier + ": " + e.getMessage();
                        } finally {
                            slowest.accumulate((System.nanoTime() - t0) / 1_000_000);
                        }
                    }
                }));
            }

            int ok = 0;
            List<String> messages = new ArrayList<>();
            for (Future<String> f : futures) {
                String r = f.get(120, TimeUnit.SECONDS);
                if (r.startsWith("OK|")) ok++;
                messages.add((r.startsWith("OK|") ? "  ✔ " : "  ✘ ") + r.substring(3));
            }
            return new Result(ok, cashiers - ok, slowest.get(), messages);
        } finally {
            pool.shutdownNow();
        }
    }

    private void printOutcome(Result r) {
        r.messages().forEach(System.out::println);
        System.out.printf("  → aceptadas: %d · rechazadas: %d · el cajero más lento tardó %d ms%n",
                r.ok(), r.rejected(), r.millis());
    }

    // =====================================================================
    //  Datos de prueba y utilidades
    // =====================================================================

    private void setup() throws SQLException {
        customerId = scalar("SELECT MIN(customer_id) FROM customers");
        employeeId = scalar("SELECT MIN(employee_id) FROM employees");
        int categoryId = scalar("SELECT MIN(category_id) FROM categories");

        cleanup();   // restos de una corrida anterior que se haya interrumpido

        String sql = "INSERT INTO products (code, name, description, unit_price, stock, min_stock, category_id) "
                + "VALUES (?, 'Producto de prueba de concurrencia', 'Se elimina al terminar la prueba', 100.00, 1, 0, ?)";
        try (PreparedStatement ps = admin.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, TEST_CODE);
            ps.setInt(2, categoryId);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                productId = keys.getInt(1);
            }
        }
        System.out.println("Producto de prueba " + TEST_CODE + " creado (product_id " + productId + ")");
    }

    /** Borra las ventas de prueba (sus detalles se borran en cascada) y el producto de prueba. */
    private void cleanup() throws SQLException {
        deleteTestSales();
        try (PreparedStatement ps = admin.prepareStatement("DELETE FROM products WHERE code = ?")) {
            ps.setString(1, TEST_CODE);
            ps.executeUpdate();
        }
    }

    private void deleteTestSales() throws SQLException {
        String sql = "DELETE FROM sales WHERE sale_id IN (SELECT sale_id FROM sale_details WHERE product_id IN "
                + "(SELECT product_id FROM products WHERE code = ?))";
        try (PreparedStatement ps = admin.prepareStatement(sql)) {
            ps.setString(1, TEST_CODE);
            ps.executeUpdate();
        }
    }

    /** Deja el escenario limpio: sin ventas de prueba y con el stock indicado. */
    private void resetScenario(int stock) throws SQLException {
        deleteTestSales();
        setStock(stock);
    }

    private void setStock(int stock) throws SQLException {
        try (PreparedStatement ps = admin.prepareStatement("UPDATE products SET stock = ? WHERE product_id = ?")) {
            ps.setInt(1, stock);
            ps.setInt(2, productId);
            ps.executeUpdate();
        }
    }

    private int stock() throws SQLException {
        return scalar("SELECT stock FROM products WHERE product_id = " + productId);
    }

    private int soldQuantity() throws SQLException {
        return scalar("SELECT COALESCE(SUM(quantity), 0) FROM sale_details WHERE product_id = " + productId);
    }

    private int scalar(String sql) throws SQLException {
        try (Statement st = admin.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private int readStock(Connection con, boolean forUpdate) throws SQLException {
        String sql = "SELECT stock FROM products WHERE product_id = ?" + (forUpdate ? " FOR UPDATE" : "");
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Ejecuta un UPDATE cuyo último parámetro es siempre el product_id. Devuelve las filas afectadas. */
    private int update(Connection con, String sql, Object... leadingParams) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            int i = 1;
            for (Object p : leadingParams) ps.setObject(i++, p);
            ps.setInt(i, productId);
            return ps.executeUpdate();
        }
    }

    private void setLockTimeout(Connection con, int seconds) throws SQLException {
        try (Statement st = con.createStatement()) {
            st.execute("SET SESSION innodb_lock_wait_timeout = " + seconds);
        }
    }

    private Sales newSale() {
        return new Sales(customerId, employeeId, Sales.PAID, "cash");
    }

    private SaleDetails newDetail(int quantity) {
        SaleDetails d = new SaleDetails(0, productId, quantity, new BigDecimal("100.00"));
        d.setProduct_code(TEST_CODE);
        d.setProduct_name("Producto de prueba de concurrencia");
        return d;
    }

    /** Las conexiones de los cajeros usan el usuario de BD de este rol (seller = como en producción). */
    private void useRole(String role) {
        Session.start(0, employeeId, APP_USER, role);
    }

    private void check(String description, boolean condition) {
        if (condition) passed++; else failed++;
        System.out.println("  " + (condition ? "[CORRECTO] " : "[ERROR]    ") + description);
    }

    private void banner(String title) {
        System.out.println("\n" + "=".repeat(78));
        System.out.println(title);
        System.out.println("=".repeat(78));
    }
}
