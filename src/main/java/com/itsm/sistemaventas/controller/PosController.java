package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.CustomersDAO;
import com.itsm.sistemaventas.DAO.ProductsDAO;
import com.itsm.sistemaventas.DAO.SalesDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.model.Customers;
import com.itsm.sistemaventas.model.Products;
import com.itsm.sistemaventas.model.SaleDetails;
import com.itsm.sistemaventas.model.Sales;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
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
import java.util.List;

/** Pantalla de caja: el vendedor arma el carrito, elige la forma de pago y cobra. */
public class PosController {

    /** Renglón del carrito. */
    public static class CartItem {
        private final Products product;
        private int quantity;

        CartItem(Products product, int quantity) {
            this.product = product;
            this.quantity = quantity;
        }

        Products getProduct() { return product; }
        int getQuantity() { return quantity; }
        void setQuantity(int quantity) { this.quantity = quantity; }

        BigDecimal getSubtotal() {
            return product.getUnit_price().multiply(BigDecimal.valueOf(quantity));
        }
    }

    @FXML private Label cashierLabel;
    @FXML private ComboBox<Customers> customerCombo;

    @FXML private TextField searchField;
    @FXML private TextField qtyField;
    @FXML private TableView<Products> productsTable;
    @FXML private TableColumn<Products, String> codeColumn;
    @FXML private TableColumn<Products, String> nameColumn;
    @FXML private TableColumn<Products, String> categoryColumn;
    @FXML private TableColumn<Products, String> priceColumn;
    @FXML private TableColumn<Products, Integer> stockColumn;

    @FXML private TableView<CartItem> cartTable;
    @FXML private TableColumn<CartItem, String> cartNameColumn;
    @FXML private TableColumn<CartItem, Integer> cartQtyColumn;
    @FXML private TableColumn<CartItem, String> cartPriceColumn;
    @FXML private TableColumn<CartItem, String> cartSubtotalColumn;

    @FXML private Label itemsLabel;
    @FXML private Label totalLabel;
    @FXML private ComboBox<String> paymentCombo;
    @FXML private VBox cashBox;
    @FXML private TextField receivedField;
    @FXML private Label changeLabel;
    @FXML private Label errorLabel;
    @FXML private Button chargeButton;

    private final ObservableList<Products> catalog = FXCollections.observableArrayList();
    private FilteredList<Products> filteredCatalog;
    private final ObservableList<CartItem> cart = FXCollections.observableArrayList();

    private int employeeId = 0;   // vendedor = empleado del usuario que inició sesión

    @FXML
    public void initialize() {
        // ---- Catálogo ----
        codeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCode()));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getName()));
        categoryColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCategory_name()));
        priceColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getUnit_price())));
        stockColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getStock()));

        filteredCatalog = new FilteredList<>(catalog, p -> true);
        SortedList<Products> sorted = new SortedList<>(filteredCatalog);
        sorted.comparatorProperty().bind(productsTable.comparatorProperty());
        productsTable.setItems(sorted);
        productsTable.setPlaceholder(new Label("No hay productos disponibles"));

        searchField.textProperty().addListener((obs, o, n) -> applyFilter(n));
        searchField.setOnAction(e -> onSearchEnter());   // Enter: agrega (útil con lector de código de barras)
        productsTable.setOnMouseClicked(e -> {
            if (e.getClickCount() == 2) onAdd();
        });

        // ---- Carrito ----
        cartNameColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().getProduct().getName()));
        cartQtyColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getQuantity()));
        cartPriceColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getProduct().getUnit_price())));
        cartSubtotalColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getSubtotal())));
        cartTable.setItems(cart);
        cartTable.setPlaceholder(new Label("El carrito está vacío"));

        // ---- Cobro ----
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
        paymentCombo.setValue("cash");

        // El campo de "efectivo recibido" solo aparece con pago en efectivo
        cashBox.visibleProperty().bind(paymentCombo.valueProperty().isEqualTo("cash"));
        cashBox.managedProperty().bind(cashBox.visibleProperty());
        receivedField.textProperty().addListener((obs, o, n) -> updateChange());
        paymentCombo.valueProperty().addListener((obs, o, n) -> updateChange());

        chargeButton.disableProperty().bind(Bindings.isEmpty(cart));

        // Stock en rojo cuando está bajo el mínimo
        stockColumn.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                setText(String.valueOf(item));
                Products p = getTableRow() != null ? getTableRow().getItem() : null;
                setStyle(p != null && p.getStock() <= p.getMin_stock()
                        ? "-fx-text-fill: #d64545; -fx-font-weight: bold;" : "");
            }
        });

        updateTotals();
        loadData();
    }

    /** Lo llama MainController: el vendedor es el empleado asociado al usuario que inició sesión. */
    public void setSeller(int employeeId, String username) {
        this.employeeId = employeeId;
        cashierLabel.setText("Vendedor: " + username);
    }

    // ---------------------- Carga de datos ----------------------

    private record PosData(List<Products> products, List<Customers> customers) {}

    /** Carga productos con stock y clientes activos en un hilo aparte. */
    private void loadData() {
        Task<PosData> task = new Task<>() {
            @Override
            protected PosData call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    List<Products> products = new ProductsDAO(con).getAllProducts().stream()
                            .filter(p -> p.getIs_active() == 1 && p.getStock() > 0)
                            .toList();
                    List<Customers> customers = new CustomersDAO(con).getAllCustomers().stream()
                            .filter(c -> c.getIs_active() == 1)
                            .toList();
                    return new PosData(products, customers);
                }
            }
        };

        task.setOnSucceeded(e -> {
            PosData data = task.getValue();
            catalog.setAll(data.products());

            Customers selected = customerCombo.getValue();
            customerCombo.getItems().setAll(data.customers());
            if (selected != null) {
                data.customers().stream()
                        .filter(c -> c.getCustomer_id() == selected.getCustomer_id())
                        .findFirst().ifPresent(customerCombo::setValue);
            }
            if (customerCombo.getValue() == null) {
                // Si existe un cliente tipo "Público general" / "Mostrador", se deja seleccionado
                data.customers().stream()
                        .filter(c -> {
                            String n = c.getFullName().toLowerCase();
                            return n.contains("general") || n.contains("mostrador");
                        })
                        .findFirst().ifPresent(customerCombo::setValue);
            }
        });

        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void applyFilter(String text) {
        String query = text == null ? "" : text.trim().toLowerCase();
        filteredCatalog.setPredicate(p -> query.isEmpty()
                || p.getCode().toLowerCase().contains(query)
                || p.getName().toLowerCase().contains(query)
                || p.getCategory_name().toLowerCase().contains(query));
    }

    // ---------------------- Carrito ----------------------

    /** Enter en el buscador: agrega el producto cuyo código coincide exacto, o el único resultado. */
    private void onSearchEnter() {
        String query = searchField.getText() == null ? "" : searchField.getText().trim();
        if (query.isEmpty()) return;

        Products match = filteredCatalog.stream()
                .filter(p -> p.getCode().equalsIgnoreCase(query))
                .findFirst()
                .orElse(filteredCatalog.size() == 1 ? filteredCatalog.get(0) : null);

        if (match == null) {
            showError("Hay varios resultados: selecciona uno de la tabla y pulsa Agregar.");
            return;
        }

        if (addToCart(match, parseQuantity())) {
            searchField.clear();
            qtyField.setText("1");
        }
    }

    @FXML
    private void onAdd() {
        Products selected = productsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showError("Selecciona un producto de la tabla.");
            return;
        }
        if (addToCart(selected, parseQuantity())) {
            qtyField.setText("1");
        }
    }

    /** Devuelve la cantidad capturada, o -1 si no es válida (ya muestra el error). */
    private int parseQuantity() {
        try {
            int qty = Integer.parseInt(qtyField.getText().trim());
            if (qty <= 0) throw new NumberFormatException();
            return qty;
        } catch (NumberFormatException e) {
            showError("La cantidad debe ser un entero mayor a 0.");
            return -1;
        }
    }

    private boolean addToCart(Products product, int qty) {
        if (qty <= 0) return false;
        clearError();

        CartItem existing = findInCart(product);
        int newQty = (existing == null ? 0 : existing.getQuantity()) + qty;

        if (newQty > product.getStock()) {
            showError("Solo hay " + product.getStock() + " en stock de \"" + product.getName() + "\".");
            return false;
        }

        if (existing == null) {
            cart.add(new CartItem(product, qty));
        } else {
            existing.setQuantity(newQty);
            cartTable.refresh();
        }
        updateTotals();
        return true;
    }

    private CartItem findInCart(Products product) {
        for (CartItem item : cart) {
            if (item.getProduct().getProduct_id() == product.getProduct_id()) return item;
        }
        return null;
    }

    @FXML
    private void onIncrease() {
        CartItem item = cartTable.getSelectionModel().getSelectedItem();
        if (item == null) { showError("Selecciona un renglón del carrito."); return; }
        clearError();

        if (item.getQuantity() + 1 > item.getProduct().getStock()) {
            showError("Solo hay " + item.getProduct().getStock() + " en stock de \"" + item.getProduct().getName() + "\".");
            return;
        }
        item.setQuantity(item.getQuantity() + 1);
        cartTable.refresh();
        updateTotals();
    }

    @FXML
    private void onDecrease() {
        CartItem item = cartTable.getSelectionModel().getSelectedItem();
        if (item == null) { showError("Selecciona un renglón del carrito."); return; }
        clearError();

        if (item.getQuantity() <= 1) {
            cart.remove(item);
        } else {
            item.setQuantity(item.getQuantity() - 1);
            cartTable.refresh();
        }
        updateTotals();
    }

    @FXML
    private void onRemove() {
        CartItem item = cartTable.getSelectionModel().getSelectedItem();
        if (item == null) { showError("Selecciona un renglón del carrito."); return; }
        clearError();
        cart.remove(item);
        updateTotals();
    }

    @FXML
    private void onClear() {
        clearError();
        cart.clear();
        receivedField.clear();
        updateTotals();
    }

    // ---------------------- Totales ----------------------

    private BigDecimal getTotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : cart) total = total.add(item.getSubtotal());
        return total;
    }

    private void updateTotals() {
        int units = cart.stream().mapToInt(CartItem::getQuantity).sum();
        itemsLabel.setText(units == 1 ? "1 artículo" : units + " artículos");
        totalLabel.setText(String.format("$%,.2f", getTotal()));
        updateChange();
    }

    /** Parsea el efectivo recibido; null si está vacío o no es válido. */
    private BigDecimal parseReceived() {
        String text = receivedField.getText() == null ? "" : receivedField.getText().trim().replace(",", "");
        if (text.isEmpty()) return null;
        try {
            return new BigDecimal(text).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void updateChange() {
        BigDecimal received = parseReceived();
        if (!"cash".equals(paymentCombo.getValue()) || received == null || cart.isEmpty()) {
            changeLabel.setText("");
            return;
        }
        BigDecimal diff = received.subtract(getTotal());
        changeLabel.setText(diff.signum() >= 0
                ? String.format("Cambio: $%,.2f", diff)
                : String.format("Faltan: $%,.2f", diff.negate()));
    }

    // ---------------------- Cobro ----------------------

    @FXML
    private void onCharge() {
        clearError();

        if (employeeId <= 0) { showError("No se pudo identificar al vendedor. Vuelve a iniciar sesión."); return; }
        Customers customer = customerCombo.getValue();
        if (customer == null) { showError("Selecciona el cliente."); return; }
        if (cart.isEmpty()) { showError("El carrito está vacío."); return; }
        String payment = paymentCombo.getValue();
        if (payment == null) { showError("Selecciona la forma de pago."); return; }

        BigDecimal total = getTotal();
        BigDecimal received = null;
        BigDecimal change = BigDecimal.ZERO;

        if ("cash".equals(payment)) {
            String text = receivedField.getText() == null ? "" : receivedField.getText().trim();
            if (!text.isEmpty()) {
                received = parseReceived();
                if (received == null) { showError("El efectivo recibido no es un número válido."); return; }
                if (received.compareTo(total) < 0) { showError("El efectivo recibido no alcanza para cubrir el total."); return; }
                change = received.subtract(total);
            }
        }

        // Se arma la venta: se cobra en el momento, por eso se guarda directamente como "pagada"
        Sales sale = new Sales(customer.getCustomer_id(), employeeId, Sales.PAID, payment);
        List<SaleDetails> details = new ArrayList<>();
        for (CartItem item : cart) {
            details.add(new SaleDetails(0, item.getProduct().getProduct_id(),
                    item.getQuantity(), item.getProduct().getUnit_price()));
        }

        int saleId;
        try (Connection con = ConexionDB.getConnection()) {
            saleId = new SalesDAO(con).registerSaleWithDetails(sale, details);
        } catch (SQLException e) {
            e.printStackTrace();
            String msg = e.getMessage() == null ? "" : e.getMessage();
            if (msg.contains("Stock insuficiente")) {
                showError("Stock insuficiente: alguien más vendió alguno de estos productos. "
                        + "La venta no se guardó; actualiza la lista y revisa el carrito.");
                loadData();
            } else {
                showError("No se pudo guardar la venta. Revisa la conexión e inténtalo de nuevo.");
            }
            return;
        }

        StringBuilder summary = new StringBuilder();
        summary.append("Venta #").append(saleId).append(" registrada.\n\n")
                .append("Cliente: ").append(customer.getFullName()).append('\n')
                .append("Pago: ").append(Sales.paymentLabel(payment)).append('\n')
                .append(String.format("Total: $%,.2f", total));
        if (received != null) {
            summary.append(String.format("%nRecibido: $%,.2f%nCambio: $%,.2f", received, change));
        }
        showAlert(Alert.AlertType.INFORMATION, "Venta cobrada", summary.toString());

        // Listo para el siguiente cliente
        cart.clear();
        receivedField.clear();
        paymentCombo.setValue("cash");
        searchField.clear();
        updateTotals();
        loadData();   // refresca el stock mostrado
    }

    // ---------------------- Utilidades ----------------------

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void clearError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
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
