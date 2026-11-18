package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.CustomersDAO;
import com.itsm.sistemaventas.DAO.ProductsDAO;
import com.itsm.sistemaventas.DAO.SalesDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.model.Customers;
import com.itsm.sistemaventas.model.Products;
import com.itsm.sistemaventas.model.SaleDetails;
import com.itsm.sistemaventas.model.Sales;
import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Session;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pantalla "Vender": catálogo de productos a la izquierda, carrito y cobro a la derecha.
 * <p>
 * Los productos se acumulan en el carrito (en memoria) y NADA se escribe en la BD hasta pulsar "Cobrar".
 * Entonces SalesDAO.registerSaleWithDetails guarda la venta y todos sus renglones en UNA transacción
 * (COMMIT si todo sale bien, ROLLBACK si algo falla), así que una venta fallida no deja cambios a medias.
 * El descuento de stock y el total los hacen los triggers de la BD.
 */
public class SellController {

    private static final String CUSTOMER_PROMPT = "Selecciona un cliente";

    @FXML private VBox rootBox;
    @FXML private Label sellerLabel;
    @FXML private ComboBox<Customers> customerCombo;

    // Productos
    @FXML private TextField searchField;
    @FXML private TextField quantityField;
    @FXML private Label errorLabel;
    @FXML private TableView<Products> productsTable;
    @FXML private TableColumn<Products, String> codeColumn;
    @FXML private TableColumn<Products, String> nameColumn;
    @FXML private TableColumn<Products, String> categoryColumn;
    @FXML private TableColumn<Products, String> priceColumn;
    @FXML private TableColumn<Products, Integer> stockColumn;

    // Carrito
    @FXML private Label itemsLabel;
    @FXML private TableView<CartItem> cartTable;
    @FXML private TableColumn<CartItem, String> cartProductColumn;
    @FXML private TableColumn<CartItem, Integer> cartQtyColumn;
    @FXML private TableColumn<CartItem, String> cartPriceColumn;
    @FXML private TableColumn<CartItem, String> cartSubtotalColumn;
    @FXML private Label totalLabel;
    @FXML private ComboBox<String> paymentCombo;
    @FXML private VBox cashBox;
    @FXML private TextField cashField;
    @FXML private Label changeLabel;
    @FXML private Label cartErrorLabel;
    @FXML private Button checkoutButton;

    private final ObservableList<Products> masterProducts = FXCollections.observableArrayList();
    private FilteredList<Products> filteredProducts;
    private SortedList<Products> sortedProducts;
    private final Label productsPlaceholder = new Label("Cargando...");

    /** El extractor hace que cambiar la cantidad de un renglón también avise a la lista (total, contador...). */
    private final ObservableList<CartItem> cart =
            FXCollections.observableArrayList(item -> new Observable[]{item.quantityProperty()});

    private boolean busy = false;   // true mientras se guarda la venta

    /** Un renglón del carrito: producto + cantidad. Solo vive en memoria hasta cobrar. */
    private static final class CartItem {
        private Products product;
        private final IntegerProperty quantity = new SimpleIntegerProperty();

        CartItem(Products product, int quantity) {
            this.product = product;
            this.quantity.set(quantity);
        }

        Products getProduct() { return product; }
        void setProduct(Products product) { this.product = product; }

        IntegerProperty quantityProperty() { return quantity; }
        int getQuantity() { return quantity.get(); }
        void setQuantity(int value) { quantity.set(value); }

        BigDecimal getSubtotal() {
            return product.getUnit_price().multiply(BigDecimal.valueOf(getQuantity()));
        }
    }

    private record LoadedData(List<Products> products, List<Customers> customers) {}

    // ---------------------- Inicio ----------------------

    @FXML
    public void initialize() {
        sellerLabel.setText("Vendedor: " + Session.getUsername());

        setupCustomerCombo();
        setupPaymentCombo();
        setupProductsTable();
        setupCartTable();

        cart.addListener((ListChangeListener<CartItem>) c -> updateTotals());
        cashField.textProperty().addListener((obs, oldText, newText) -> updateChange());
        updateTotals();

        loadData();
    }

    private void setupCustomerCombo() {
        customerCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Customers c) {
                return c == null ? "" : c.getFullName();
            }

            @Override
            public Customers fromString(String s) {
                return null;
            }
        });

        // Botón del combo: muestra el texto de ayuda cuando no hay cliente elegido (también tras vaciar la venta)
        customerCombo.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(Customers item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(CUSTOMER_PROMPT);
                    setStyle("-fx-text-fill: #94a3b8;");
                } else {
                    setText(item.getFullName());
                    setStyle("-fx-text-fill: #0f172a;");
                }
            }
        });
    }

    private void setupPaymentCombo() {
        paymentCombo.getItems().addAll("cash", "card", "transfer", "other");
        paymentCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String s) {
                return Sales.paymentLabel(s);
            }

            @Override
            public String fromString(String s) {
                return null;
            }
        });
        paymentCombo.valueProperty().addListener((obs, oldValue, newValue) -> {
            boolean cash = "cash".equals(newValue);
            cashBox.setVisible(cash);
            cashBox.setManaged(cash);
            updateChange();
        });
        paymentCombo.setValue("cash");
    }

    private void setupProductsTable() {
        codeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCode()));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getName()));
        categoryColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCategory_name()));
        priceColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(money(c.getValue().getUnit_price())));
        stockColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getStock()));

        filteredProducts = new FilteredList<>(masterProducts, p -> true);
        sortedProducts = new SortedList<>(filteredProducts);
        sortedProducts.comparatorProperty().bind(productsTable.comparatorProperty());
        productsTable.setItems(sortedProducts);
        productsTable.setPlaceholder(productsPlaceholder);

        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        // Doble clic en un producto = agregarlo al carrito
        productsTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && productsTable.getSelectionModel().getSelectedItem() != null) {
                onAddProduct();
            }
        });
    }

    private void setupCartTable() {
        cartProductColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getProduct().getName()));
        cartQtyColumn.setCellValueFactory(c -> c.getValue().quantityProperty().asObject());
        cartPriceColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(money(c.getValue().getProduct().getUnit_price())));
        cartSubtotalColumn.setCellValueFactory(c -> {
            CartItem item = c.getValue();
            return Bindings.createStringBinding(() -> money(item.getSubtotal()), item.quantityProperty());
        });

        cartTable.setItems(cart);
        cartTable.setPlaceholder(new Label("El carrito está vacío"));
    }

    // ---------------------- Carga de datos ----------------------

    /** Carga productos activos y clientes activos (en un hilo aparte para no congelar la interfaz). */
    private void loadData() {
        productsPlaceholder.setText("Cargando...");

        Task<LoadedData> task = new Task<>() {
            @Override
            protected LoadedData call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    return new LoadedData(new ProductsDAO(con).getAllProducts(),
                            new CustomersDAO(con).getAllCustomers());
                }
            }
        };

        task.setOnSucceeded(e -> {
            LoadedData data = task.getValue();

            List<Products> active = data.products().stream().filter(p -> p.getIs_active() == 1).toList();
            masterProducts.setAll(active);
            productsPlaceholder.setText("No hay productos disponibles");

            // Se conserva el cliente elegido, si sigue existiendo
            Customers current = customerCombo.getValue();
            List<Customers> customers = data.customers().stream().filter(c -> c.getIs_active() == 1).toList();
            customerCombo.getItems().setAll(customers);
            if (current != null) {
                customers.stream()
                        .filter(c -> c.getCustomer_id() == current.getCustomer_id())
                        .findFirst().ifPresent(customerCombo::setValue);
            }

            reconcileCart(active);
        });

        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            productsPlaceholder.setText("No se pudieron cargar los datos");
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        });

        startThread(task);
    }

    /**
     * Si el carrito ya tenía productos y se recargó el catálogo (p. ej. tras un error de stock), se ajusta
     * al stock y precio actuales: se quitan los productos agotados y se topan las cantidades al stock.
     */
    private void reconcileCart(List<Products> fresh) {
        if (cart.isEmpty()) return;

        Map<Integer, Products> byId = new HashMap<>();
        for (Products p : fresh) byId.put(p.getProduct_id(), p);

        boolean changed = false;
        for (CartItem item : new ArrayList<>(cart)) {
            Products p = byId.get(item.getProduct().getProduct_id());
            if (p == null || p.getStock() <= 0) {
                cart.remove(item);
                changed = true;
                continue;
            }
            if (p.getUnit_price().compareTo(item.getProduct().getUnit_price()) != 0) changed = true;
            item.setProduct(p);
            if (item.getQuantity() > p.getStock()) {
                item.setQuantity(p.getStock());
                changed = true;
            }
        }
        cartTable.refresh();
        updateTotals();
        if (changed) {
            showMessage(cartErrorLabel, "El carrito se ajustó a los cambios de stock o precio.");
        }
    }

    private void applyFilter(String text) {
        String query = text == null ? "" : text.trim().toLowerCase();

        filteredProducts.setPredicate(p -> {
            if (query.isEmpty()) return true;
            return p.getCode().toLowerCase().contains(query)
                    || p.getName().toLowerCase().contains(query)
                    || p.getCategory_name().toLowerCase().contains(query);
        });
    }

    // ---------------------- Productos -> carrito ----------------------

    /** Enter en el buscador: agrega el producto cuyo código coincide exacto, o el primero de la lista. */
    @FXML
    private void onSearchEnter() {
        addFromInput(false);
    }

    /** Botón "Agregar", Enter en la cantidad o doble clic: agrega el producto seleccionado (o el buscado). */
    @FXML
    private void onAddProduct() {
        addFromInput(true);
    }

    private void addFromInput(boolean preferSelection) {
        clearMessages();

        int qty = parseQuantity();
        if (qty < 0) return;

        Products product = pickProduct(preferSelection);
        if (product == null) {
            String q = searchField.getText() == null ? "" : searchField.getText().trim();
            showMessage(errorLabel, q.isEmpty()
                    ? "Selecciona un producto de la tabla o búscalo por código o nombre."
                    : "No se encontró ningún producto con \"" + q + "\".");
            return;
        }

        if (addToCart(product, qty)) {
            searchField.clear();
            quantityField.setText("1");
            searchField.requestFocus();
        }
    }

    private Products pickProduct(boolean preferSelection) {
        if (preferSelection) {
            Products selected = productsTable.getSelectionModel().getSelectedItem();
            if (selected != null) return selected;
        }

        String q = searchField.getText() == null ? "" : searchField.getText().trim();
        if (q.isEmpty()) return null;

        for (Products p : sortedProducts) {
            if (p.getCode().equalsIgnoreCase(q)) return p;
        }
        return sortedProducts.isEmpty() ? null : sortedProducts.get(0);
    }

    /** Devuelve la cantidad capturada, o -1 (y muestra el error) si no es un entero mayor a 0. */
    private int parseQuantity() {
        try {
            int qty = Integer.parseInt(quantityField.getText().trim());
            if (qty <= 0) throw new NumberFormatException();
            return qty;
        } catch (NumberFormatException e) {
            showMessage(errorLabel, "La cantidad debe ser un entero mayor a 0.");
            quantityField.requestFocus();
            return -1;
        }
    }

    /** Agrega (o suma) el producto al carrito sin pasar del stock disponible. */
    private boolean addToCart(Products product, int qty) {
        CartItem existing = findInCart(product.getProduct_id());
        int inCart = existing == null ? 0 : existing.getQuantity();

        if (product.getStock() <= 0) {
            showMessage(errorLabel, "\"" + product.getName() + "\" no tiene stock disponible.");
            return false;
        }
        if (inCart + qty > product.getStock()) {
            showMessage(errorLabel, "Stock insuficiente de \"" + product.getName() + "\". Disponible: "
                    + product.getStock() + (inCart > 0 ? " (ya hay " + inCart + " en el carrito)." : "."));
            return false;
        }

        CartItem item;
        if (existing == null) {
            item = new CartItem(product, qty);
            cart.add(item);
        } else {
            item = existing;
            item.setQuantity(inCart + qty);
        }
        cartTable.getSelectionModel().select(item);
        return true;
    }

    private CartItem findInCart(int productId) {
        for (CartItem item : cart) {
            if (item.getProduct().getProduct_id() == productId) return item;
        }
        return null;
    }

    // ---------------------- Botones del carrito ----------------------

    @FXML
    private void onIncrease() {
        clearMessages();
        CartItem item = selectedCartItem();
        if (item == null) return;

        if (item.getQuantity() + 1 > item.getProduct().getStock()) {
            showMessage(cartErrorLabel, "Stock insuficiente. Disponible: " + item.getProduct().getStock() + ".");
            return;
        }
        item.setQuantity(item.getQuantity() + 1);
    }

    @FXML
    private void onDecrease() {
        clearMessages();
        CartItem item = selectedCartItem();
        if (item == null) return;

        if (item.getQuantity() <= 1) {
            cart.remove(item);
        } else {
            item.setQuantity(item.getQuantity() - 1);
        }
    }

    @FXML
    private void onRemove() {
        clearMessages();
        CartItem item = selectedCartItem();
        if (item != null) cart.remove(item);
    }

    @FXML
    private void onClear() {
        clearMessages();
        if (cart.isEmpty()) return;
        if (confirm("Vaciar carrito", "¿Quitar todos los productos del carrito?", "Vaciar")) {
            cart.clear();
        }
    }

    private CartItem selectedCartItem() {
        CartItem item = cartTable.getSelectionModel().getSelectedItem();
        if (item == null) showMessage(cartErrorLabel, "Selecciona un producto del carrito.");
        return item;
    }

    // ---------------------- Totales y cambio ----------------------

    private BigDecimal cartTotal() {
        return cart.stream().map(CartItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void updateTotals() {
        int units = cart.stream().mapToInt(CartItem::getQuantity).sum();
        itemsLabel.setText(units == 1 ? "1 artículo" : units + " artículos");
        totalLabel.setText(money(cartTotal()));
        checkoutButton.setDisable(cart.isEmpty() || busy);
        updateChange();
    }

    /** Con pago en efectivo, muestra el cambio (o lo que falta) según el efectivo recibido. */
    private void updateChange() {
        BigDecimal received = "cash".equals(paymentCombo.getValue()) ? parseMoney(cashField.getText()) : null;
        BigDecimal total = cartTotal();

        if (received == null || total.signum() <= 0) {
            changeLabel.setVisible(false);
            changeLabel.setManaged(false);
            return;
        }

        boolean enough = received.compareTo(total) >= 0;
        changeLabel.getStyleClass().setAll("label", enough ? "change-label" : "error-label");
        changeLabel.setText(enough
                ? "Cambio: " + money(received.subtract(total))
                : "Faltan " + money(total.subtract(received)));
        changeLabel.setVisible(true);
        changeLabel.setManaged(true);
    }

    // ---------------------- Cobrar (transacción) ----------------------

    @FXML
    private void onCheckout() {
        if (!Session.can(Resource.SALES, Action.CREATE) || !Session.can(Resource.SALE_DETAILS, Action.CREATE)) {
            return;
        }
        clearMessages();
        if (cart.isEmpty() || busy) return;

        Customers customer = customerCombo.getValue();
        if (customer == null) {
            showMessage(cartErrorLabel, "Selecciona un cliente antes de cobrar.");
            customerCombo.requestFocus();
            return;
        }

        String payment = paymentCombo.getValue();
        BigDecimal total = cartTotal();
        BigDecimal received = null;
        BigDecimal change = BigDecimal.ZERO;

        if ("cash".equals(payment)) {
            received = parseMoney(cashField.getText());
            if (received == null) {
                showMessage(cartErrorLabel, "Ingresa el efectivo recibido.");
                cashField.requestFocus();
                return;
            }
            if (received.compareTo(total) < 0) {
                showMessage(cartErrorLabel, "El efectivo recibido es menor al total.");
                cashField.requestFocus();
                return;
            }
            change = received.subtract(total);
        }

        // Se arma la venta a partir del carrito (el sale_id lo genera la BD dentro de la transacción)
        Sales sale = new Sales(customer.getCustomer_id(), Session.getEmployeeId(), Sales.PAID, payment);
        List<SaleDetails> details = new ArrayList<>();
        for (CartItem item : cart) {
            Products p = item.getProduct();
            SaleDetails d = new SaleDetails(0, p.getProduct_id(), item.getQuantity(), p.getUnit_price());
            d.setProduct_code(p.getCode());
            d.setProduct_name(p.getName());
            details.add(d);
        }

        saveSale(sale, details, customer, total, received, change);
    }

    private void saveSale(Sales sale, List<SaleDetails> details, Customers customer,
                          BigDecimal total, BigDecimal received, BigDecimal change) {
        setBusy(true);

        Task<Integer> task = new Task<>() {
            @Override
            protected Integer call() throws Exception {
                // Una conexión, una transacción: COMMIT al final o ROLLBACK si algo falla
                try (Connection con = ConexionDB.getConnection()) {
                    return new SalesDAO(con).registerSaleWithDetails(sale, details);
                }
            }
        };

        task.setOnSucceeded(e -> {
            setBusy(false);
            int saleId = task.getValue();

            String message = "Venta #" + saleId + " registrada correctamente."
                    + "\nCliente: " + customer.getFullName()
                    + "\nTotal: " + money(total)
                    + "\nForma de pago: " + Sales.paymentLabel(sale.getPayment_method());
            if (received != null) {
                message += "\nEfectivo recibido: " + money(received) + "\nCambio: " + money(change);
            }

            resetSale();
            loadData();   // refresca el stock mostrado
            showAlert(Alert.AlertType.INFORMATION, "Venta registrada", message);
        });

        task.setOnFailed(e -> {
            setBusy(false);
            Throwable error = task.getException();
            error.printStackTrace();

            showAlert(Alert.AlertType.ERROR, "No se pudo registrar la venta", failureMessage(error));
            loadData();   // el stock pudo cambiar: se recarga y se ajusta el carrito
        });

        startThread(task);
    }

    /** Texto para el usuario. El ROLLBACK ya se hizo en el DAO, así que la BD quedó como estaba. */
    private String failureMessage(Throwable error) {
        String reason;
        if (error instanceof SQLException sql) {
            if ("45000".equals(sql.getSQLState())) {
                reason = sql.getMessage();                       // SIGNAL del trigger (stock insuficiente)
            } else if (sql.getErrorCode() == 3819) {
                reason = "Stock insuficiente: otro cajero acaba de vender estas piezas.";   // CHECK stock >= 0
            } else if (SalesDAO.isLockTimeout(sql)) {
                reason = "Otro cajero está vendiendo el mismo producto y tardó demasiado en terminar. "
                        + "Inténtalo de nuevo en unos segundos.";
            } else if (SalesDAO.isDeadlock(sql)) {
                reason = "El sistema estaba ocupado con otra venta del mismo producto. Inténtalo de nuevo.";
            } else if (sql.getSQLState() != null && sql.getSQLState().startsWith("08")) {
                reason = "No se pudo conectar a la base de datos.";
            } else {
                reason = "Ocurrió un error al guardar la venta.\nDetalle: " + sql.getMessage();
            }
        } else {
            reason = "Ocurrió un error inesperado: " + error.getMessage();
        }
        return reason + "\n\nNo se guardó ningún cambio: ni la venta ni el descuento de inventario. "
                + "Revisa el carrito e inténtalo de nuevo.";
    }

    /** Deja la pantalla lista para la siguiente venta. */
    private void resetSale() {
        cart.clear();
        customerCombo.setValue(null);
        paymentCombo.setValue("cash");
        cashField.clear();
        searchField.clear();
        quantityField.setText("1");
        clearMessages();
    }

    /** Mientras se guarda la venta se bloquea la pantalla para que el carrito no cambie a medias. */
    private void setBusy(boolean value) {
        busy = value;
        rootBox.setDisable(value);
        updateTotals();
    }

    // ---------------------- Utilidades ----------------------

    private static String money(BigDecimal value) {
        return String.format("$%,.2f", value);
    }

    /** Convierte el texto a dinero con 2 decimales; null si está vacío, no es número o es negativo. */
    private static BigDecimal parseMoney(String text) {
        if (text == null || text.isBlank()) return null;
        try {
            BigDecimal value = new BigDecimal(text.trim().replace(",", "")).setScale(2, RoundingMode.HALF_UP);
            return value.signum() < 0 ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void showMessage(Label label, String message) {
        label.setText(message);
        label.setVisible(true);
        label.setManaged(true);
    }

    private void clearMessages() {
        for (Label label : new Label[]{errorLabel, cartErrorLabel}) {
            label.setVisible(false);
            label.setManaged(false);
        }
    }

    private void startThread(Task<?> task) {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private boolean confirm(String title, String message, String okText) {
        ButtonType ok = new ButtonType(okText, ButtonBar.ButtonData.OK_DONE);
        ButtonType cancel = new ButtonType("Volver", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, message, ok, cancel);
        confirm.setTitle(title);
        confirm.setHeaderText(null);
        Window owner = getWindow();
        if (owner != null) confirm.initOwner(owner);

        Optional<ButtonType> answer = confirm.showAndWait();
        return answer.isPresent() && answer.get() == ok;
    }

    private Window getWindow() {
        return productsTable.getScene() != null ? productsTable.getScene().getWindow() : null;
    }

    private void showAlert(Alert.AlertType type, String title, String message) {
        Alert alert = new Alert(type);
        Window owner = getWindow();
        if (owner != null) alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}
