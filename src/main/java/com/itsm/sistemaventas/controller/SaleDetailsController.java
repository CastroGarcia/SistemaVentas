package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.ProductsDAO;
import com.itsm.sistemaventas.DAO.SaleDetailsDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Session;
import com.itsm.sistemaventas.security.UiGuard;
import com.itsm.sistemaventas.model.Products;
import com.itsm.sistemaventas.model.SaleDetails;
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
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class SaleDetailsController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private Label countLabel;
    @FXML private TextField searchField;
    @FXML private Button newButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private TableView<SaleDetails> detailsTable;
    @FXML private TableColumn<SaleDetails, Integer> idColumn;
    @FXML private TableColumn<SaleDetails, Integer> saleColumn;
    @FXML private TableColumn<SaleDetails, String> productColumn;
    @FXML private TableColumn<SaleDetails, Integer> quantityColumn;
    @FXML private TableColumn<SaleDetails, String> priceColumn;
    @FXML private TableColumn<SaleDetails, String> subtotalColumn;
    @FXML private TableColumn<SaleDetails, String> updatedColumn;

    private final ObservableList<SaleDetails> masterData = FXCollections.observableArrayList();
    private FilteredList<SaleDetails> filteredData;
    private final Label placeholder = new Label("Cargando...");

    @FXML
    public void initialize() {
        UiGuard.applyCrud(Resource.SALE_DETAILS, newButton, editButton, deleteButton);
        idColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getSale_detail_id()));
        saleColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getSale_id()));
        productColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().getProduct_code() + " – " + c.getValue().getProduct_name()));
        quantityColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getQuantity()));
        priceColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getUnit_price())));
        subtotalColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getSubtotal())));
        updatedColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatDate(c.getValue().getUpdated_at())));

        filteredData = new FilteredList<>(masterData, d -> true);
        SortedList<SaleDetails> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(detailsTable.comparatorProperty());
        detailsTable.setItems(sortedData);
        detailsTable.setPlaceholder(placeholder);

        filteredData.addListener((ListChangeListener<SaleDetails>) c -> updateCount());
        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        // Doble clic en una fila = Modificar
        detailsTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && detailsTable.getSelectionModel().getSelectedItem() != null) {
                onEdit();
            }
        });

        loadDetails();
    }

    // ---------------------- Carga y filtro ----------------------

    private void loadDetails() {
        placeholder.setText("Cargando...");

        Task<List<SaleDetails>> task = new Task<>() {
            @Override
            protected List<SaleDetails> call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    return new SaleDetailsDAO(con).getAllSaleDetails();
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

        filteredData.setPredicate(d -> {
            if (query.isEmpty()) return true;
            return String.valueOf(d.getSale_detail_id()).contains(query)
                    || String.valueOf(d.getSale_id()).contains(query)
                    || d.getProduct_code().toLowerCase().contains(query)
                    || d.getProduct_name().toLowerCase().contains(query);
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
        if (!Session.can(Resource.SALE_DETAILS, Action.CREATE)) return;
        List<Products> products = loadProductsForForm();
        if (products == null) return;

        if (products.stream().noneMatch(p -> p.getIs_active() == 1)) {
            showAlert(Alert.AlertType.INFORMATION, "Nuevo detalle", "Primero registra al menos un producto activo.");
            return;
        }

        SaleDetails newDetail = showForm(null, products);
        if (newDetail == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new SaleDetailsDAO(con).registerSaleDetail(newDetail)) {
                loadDetails();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que la venta exista, que el producto no esté ya en esa venta "
                                + "y que haya stock suficiente.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onEdit() {
        if (!Session.can(Resource.SALE_DETAILS, Action.UPDATE)) return;
        SaleDetails selected = detailsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Modificar", "Selecciona un detalle de la tabla.");
            return;
        }

        List<Products> products = loadProductsForForm();
        if (products == null) return;

        SaleDetails edited = showForm(selected, products);
        if (edited == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new SaleDetailsDAO(con).updateSaleDetail(edited)) {
                loadDetails();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar", "No se pudo actualizar el detalle.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onDelete() {
        if (!Session.can(Resource.SALE_DETAILS, Action.DELETE)) return;
        SaleDetails selected = detailsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Eliminar", "Selecciona un detalle de la tabla.");
            return;
        }

        ButtonType eliminar = new ButtonType("Eliminar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Eliminar \"" + selected.getProduct_name() + "\" de la venta #" + selected.getSale_id()
                        + "? Se devolverá el stock y se recalculará el total de la venta.",
                eliminar, cancelar);
        confirm.setTitle("Eliminar detalle");
        confirm.setHeaderText(null);
        Window owner = getWindow();
        if (owner != null) confirm.initOwner(owner);

        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != eliminar) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new SaleDetailsDAO(con).deleteSaleDetail(selected.getSale_detail_id())) {
                loadDetails();
            } else {
                showAlert(Alert.AlertType.ERROR, "Error", "No se pudo eliminar el detalle.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onRefresh() {
        loadDetails();
    }

    // ---------------------- Formulario ----------------------

    /** Lee los productos (con stock actual) para el formulario. Devuelve null si falla la conexión. */
    private List<Products> loadProductsForForm() {
        try (Connection con = ConexionDB.getConnection()) {
            return new ProductsDAO(con).getAllProducts();
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
            return null;
        }
    }

    /** Abre el formulario (detail == null -> nuevo). Devuelve el detalle capturado o null si cancelaron. */
    private SaleDetails showForm(SaleDetails detail, List<Products> products) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(VIEW_PATH + "view-form-sale-detail.fxml"));
            Parent root = loader.load();

            SaleDetailFormController form = loader.getController();
            form.setData(detail, products);

            Stage dialog = new Stage();
            Window owner = getWindow();
            if (owner != null) dialog.initOwner(owner);
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(detail == null ? "Nuevo detalle de venta" : "Modificar detalle de venta");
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

    private Window getWindow() {
        return detailsTable.getScene() != null ? detailsTable.getScene().getWindow() : null;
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
