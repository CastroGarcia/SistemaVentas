package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.CustomersDAO;
import com.itsm.sistemaventas.DAO.EmployeesDAO;
import com.itsm.sistemaventas.DAO.SaleDetailsDAO;
import com.itsm.sistemaventas.DAO.SalesDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Session;
import com.itsm.sistemaventas.security.UiGuard;
import com.itsm.sistemaventas.model.Customers;
import com.itsm.sistemaventas.model.Employees;
import com.itsm.sistemaventas.model.SaleDetails;
import com.itsm.sistemaventas.model.Sales;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class SalesController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private Label countLabel;
    @FXML private TextField searchField;
    @FXML private Button newButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private Button viewDetailsButton;
    @FXML private TableView<Sales> salesTable;
    @FXML private TableColumn<Sales, Integer> idColumn;
    @FXML private TableColumn<Sales, String> dateColumn;
    @FXML private TableColumn<Sales, String> customerColumn;
    @FXML private TableColumn<Sales, String> employeeColumn;
    @FXML private TableColumn<Sales, String> totalColumn;
    @FXML private TableColumn<Sales, String> statusColumn;
    @FXML private TableColumn<Sales, String> paymentColumn;

    private final ObservableList<Sales> masterData = FXCollections.observableArrayList();
    private FilteredList<Sales> filteredData;
    private final Label placeholder = new Label("Cargando...");

    @FXML
    public void initialize() {
        UiGuard.applyCrud(Resource.SALES, newButton, editButton, deleteButton);
        UiGuard.showIf(viewDetailsButton, Resource.SALE_DETAILS, Action.VIEW);
        idColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getSale_id()));
        dateColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatDate(c.getValue().getSale_date())));
        customerColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCustomer_name()));
        employeeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getEmployee_name()));
        totalColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getTotal())));
        statusColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(Sales.statusLabel(c.getValue().getStatus())));
        paymentColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(Sales.paymentLabel(c.getValue().getPayment_method())));

        filteredData = new FilteredList<>(masterData, s -> true);
        SortedList<Sales> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(salesTable.comparatorProperty());
        salesTable.setItems(sortedData);
        salesTable.setPlaceholder(placeholder);

        filteredData.addListener((ListChangeListener<Sales>) c -> updateCount());
        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        // Doble clic en una fila = Modificar
        salesTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && salesTable.getSelectionModel().getSelectedItem() != null) {
                onEdit();
            }
        });

        loadSales();
    }

    // ---------------------- Carga y filtro ----------------------

    private void loadSales() {
        placeholder.setText("Cargando...");

        Task<List<Sales>> task = new Task<>() {
            @Override
            protected List<Sales> call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    return new SalesDAO(con).getAllSales();
                }
            }
        };

        task.setOnSucceeded(e -> {
            masterData.setAll(task.getValue());
            placeholder.setText("No hay registros");
            updateCount();
        });

        task.setOnFailed(e -> {
            task.getException().printStackTrace();
            placeholder.setText("No se pudieron cargar los datos");
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        });

        Thread thread = new Thread(task);
        thread.setDaemon(true);
        thread.start();
    }

    private void applyFilter(String text) {
        String query = text == null ? "" : text.trim().toLowerCase();

        filteredData.setPredicate(s -> {
            if (query.isEmpty()) return true;
            return String.valueOf(s.getSale_id()).contains(query)
                    || s.getCustomer_name().toLowerCase().contains(query)
                    || s.getEmployee_name().toLowerCase().contains(query)
                    || Sales.statusLabel(s.getStatus()).toLowerCase().contains(query)
                    || Sales.paymentLabel(s.getPayment_method()).toLowerCase().contains(query)
                    || formatDate(s.getSale_date()).contains(query);
        });
        updateCount();
    }

    private void updateCount() {
        int n = filteredData.size();
        countLabel.setText(n == 1 ? "1 registro" : n + " registros");
    }

    private String formatDate(String raw) {
        if (raw == null || raw.isBlank()) return "—";
        return raw.length() >= 16 ? raw.substring(0, 16) : raw;   // yyyy-MM-dd HH:mm
    }

    // ---------------------- Botones ----------------------

    @FXML
    private void onNew() {
        if (!Session.can(Resource.SALES, Action.CREATE)) return;
        FormData data = loadFormData();
        if (data == null) return;

        if (data.customers.stream().noneMatch(c -> c.getIs_active() == 1)) {
            showAlert(Alert.AlertType.INFORMATION, "Nueva venta", "Primero registra al menos un cliente activo.");
            return;
        }
        if (data.employees.stream().noneMatch(e -> e.getIs_active() == 1)) {
            showAlert(Alert.AlertType.INFORMATION, "Nueva venta", "Primero registra al menos un empleado activo.");
            return;
        }

        Sales newSale = showForm(null, data);
        if (newSale == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            int id = new SalesDAO(con).registerSale(newSale);
            if (id > 0) {
                loadSales();
                showAlert(Alert.AlertType.INFORMATION, "Venta creada",
                        "Se creó la venta #" + id + ". Agrega sus productos en la sección \"Detalle de venta\" "
                                + "usando ese número de venta.");
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar", "No se pudo registrar la venta.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onEdit() {
        if (!Session.can(Resource.SALES, Action.UPDATE)) return;
        Sales selected = salesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Modificar", "Selecciona una venta de la tabla.");
            return;
        }

        FormData data = loadFormData();
        if (data == null) return;

        Sales edited = showForm(selected, data);
        if (edited == null) return;

        // Cancelar devuelve el stock y no se puede deshacer: se confirma antes
        boolean cancelling = Sales.CANCELLED.equals(edited.getStatus())
                && !Sales.CANCELLED.equals(selected.getStatus());
        if (cancelling && !confirm("Cancelar venta",
                "¿Cancelar la venta #" + selected.getSale_id() + "? Se devolverá el stock de sus productos "
                        + "y no podrás reactivarla.", "Cancelar venta")) {
            return;
        }

        try (Connection con = ConexionDB.getConnection()) {
            if (new SalesDAO(con).updateSale(edited)) {
                loadSales();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar", "No se pudo actualizar la venta.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onDelete() {
        if (!Session.can(Resource.SALES, Action.DELETE)) return;
        Sales selected = salesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Eliminar", "Selecciona una venta de la tabla.");
            return;
        }

        String message = "¿Eliminar la venta #" + selected.getSale_id() + " y todos sus detalles? "
                + "Esta acción no se puede deshacer.";
        if (!Sales.CANCELLED.equals(selected.getStatus())) {
            message += " Se devolverá el stock de sus productos.";
        }
        if (!confirm("Eliminar venta", message, "Eliminar")) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new SalesDAO(con).deleteSale(selected.getSale_id())) {
                loadSales();
            } else {
                showAlert(Alert.AlertType.ERROR, "Error", "No se pudo eliminar la venta.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onRefresh() {
        loadSales();
    }

    /** Muestra (solo lectura) los productos de la venta seleccionada. */
    @FXML
    private void onViewDetails() {
        if (!Session.can(Resource.SALE_DETAILS, Action.VIEW)) return;
        Sales selected = salesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Ver detalle", "Selecciona una venta de la tabla.");
            return;
        }

        List<SaleDetails> details;
        try (Connection con = ConexionDB.getConnection()) {
            details = new SaleDetailsDAO(con).getDetailsBySale(selected.getSale_id());
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
            return;
        }

        TableView<SaleDetails> table = new TableView<>(FXCollections.observableArrayList(details));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Esta venta aún no tiene productos"));
        table.setPrefSize(560, 280);

        TableColumn<SaleDetails, String> productCol = new TableColumn<>("Producto");
        productCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().getProduct_code() + " – " + c.getValue().getProduct_name()));
        TableColumn<SaleDetails, Integer> qtyCol = new TableColumn<>("Cantidad");
        qtyCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getQuantity()));
        TableColumn<SaleDetails, String> priceCol = new TableColumn<>("Precio unit.");
        priceCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getUnit_price())));
        TableColumn<SaleDetails, String> subtotalCol = new TableColumn<>("Subtotal");
        subtotalCol.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getSubtotal())));
        table.getColumns().addAll(List.of(productCol, qtyCol, priceCol, subtotalCol));

        Label title = new Label("Venta #" + selected.getSale_id() + " — " + selected.getCustomer_name());
        title.getStyleClass().add("form-title");
        Label total = new Label("Total: " + String.format("$%,.2f", selected.getTotal())
                + "   ·   " + Sales.statusLabel(selected.getStatus()));
        total.getStyleClass().add("page-subtitle");

        VBox content = new VBox(12, title, table, total);
        content.setStyle("-fx-padding: 8;");

        Dialog<Void> dialog = new Dialog<>();
        Window owner = getWindow();
        if (owner != null) dialog.initOwner(owner);
        dialog.setTitle("Detalle de la venta #" + selected.getSale_id());
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().getStylesheets().add(
                getClass().getResource("/com/itsm/sistemaventas/css/main.css").toExternalForm());
        dialog.showAndWait();
    }

    // ---------------------- Formulario ----------------------

    /** Clientes y empleados para los combos del formulario. */
    private record FormData(List<Customers> customers, List<Employees> employees) {}

    /** Devuelve null si falla la conexión. */
    private FormData loadFormData() {
        try (Connection con = ConexionDB.getConnection()) {
            return new FormData(new CustomersDAO(con).getAllCustomers(), new EmployeesDAO(con).getBasicEmployees());
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
            return null;
        }
    }

    /** Abre el formulario (sale == null -> nueva). Devuelve la venta capturada o null si cancelaron. */
    private Sales showForm(Sales sale, FormData data) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(VIEW_PATH + "view-form-sale.fxml"));
            Parent root = loader.load();

            SaleFormController form = loader.getController();
            form.setData(sale, data.customers(), data.employees());

            Stage dialog = new Stage();
            Window owner = getWindow();
            if (owner != null) dialog.initOwner(owner);
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(sale == null ? "Nueva venta" : "Modificar venta");
            dialog.setScene(new Scene(root));
            dialog.setResizable(false);
            dialog.showAndWait();

            return form.getResult();
        } catch (IOException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo abrir el formulario.");
            return null;
        }
    }

    // ---------------------- Utilidades ----------------------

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
        return salesTable.getScene() != null ? salesTable.getScene().getWindow() : null;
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
