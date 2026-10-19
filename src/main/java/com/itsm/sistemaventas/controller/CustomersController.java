package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.CustomersDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Session;
import com.itsm.sistemaventas.security.UiGuard;
import com.itsm.sistemaventas.model.Customers;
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

public class CustomersController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private Label countLabel;
    @FXML private TextField searchField;
    @FXML private Button newButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private TableView<Customers> customersTable;
    @FXML private TableColumn<Customers, Integer> idColumn;
    @FXML private TableColumn<Customers, String> nameColumn;
    @FXML private TableColumn<Customers, String> emailColumn;
    @FXML private TableColumn<Customers, String> phoneColumn;
    @FXML private TableColumn<Customers, String> addressColumn;
    @FXML private TableColumn<Customers, String> registrationColumn;
    @FXML private TableColumn<Customers, String> activeColumn;

    private final ObservableList<Customers> masterData = FXCollections.observableArrayList();
    private FilteredList<Customers> filteredData;
    private final Label placeholder = new Label("Cargando...");

    @FXML
    public void initialize() {
        UiGuard.applyCrud(Resource.CUSTOMERS, newButton, editButton, deleteButton);
        idColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getCustomer_id()));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getFullName()));
        emailColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(dash(c.getValue().getEmail())));
        phoneColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(dash(c.getValue().getPhone())));
        addressColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(dash(c.getValue().getAddress())));
        registrationColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(dash(c.getValue().getRegistration_date())));
        activeColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().getIs_active() == 1 ? "Activo" : "Inactivo"));

        filteredData = new FilteredList<>(masterData, c -> true);
        SortedList<Customers> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(customersTable.comparatorProperty());
        customersTable.setItems(sortedData);
        customersTable.setPlaceholder(placeholder);

        filteredData.addListener((ListChangeListener<Customers>) c -> updateCount());
        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        // Doble clic en una fila = Modificar
        customersTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && customersTable.getSelectionModel().getSelectedItem() != null) {
                onEdit();
            }
        });

        loadCustomers();
    }

    // ---------------------- Carga y filtro ----------------------

    private void loadCustomers() {
        placeholder.setText("Cargando...");

        Task<List<Customers>> task = new Task<>() {
            @Override
            protected List<Customers> call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    return new CustomersDAO(con).getAllCustomers();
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

        filteredData.setPredicate(c -> {
            if (query.isEmpty()) return true;
            String estado = c.getIs_active() == 1 ? "activo" : "inactivo";
            return String.valueOf(c.getCustomer_id()).contains(query)
                    || c.getFullName().toLowerCase().contains(query)
                    || (c.getEmail() != null && c.getEmail().toLowerCase().contains(query))
                    || (c.getPhone() != null && c.getPhone().toLowerCase().contains(query))
                    || (c.getAddress() != null && c.getAddress().toLowerCase().contains(query))
                    || estado.contains(query);
        });
        updateCount();
    }

    private void updateCount() {
        int n = filteredData.size();
        countLabel.setText(n == 1 ? "1 registro" : n + " registros");
    }

    private String dash(String raw) {
        return raw == null || raw.isBlank() ? "—" : raw;
    }

    // ---------------------- Botones ----------------------

    @FXML
    private void onNew() {
        if (!Session.can(Resource.CUSTOMERS, Action.CREATE)) return;
        Customers newCustomer = showForm(null);
        if (newCustomer == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new CustomersDAO(con).registerCustomer(newCustomer)) {
                loadCustomers();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que el correo no esté registrado en otro cliente.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onEdit() {
        if (!Session.can(Resource.CUSTOMERS, Action.UPDATE)) return;
        Customers selected = customersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Modificar", "Selecciona un cliente de la tabla.");
            return;
        }

        Customers edited = showForm(selected);
        if (edited == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new CustomersDAO(con).updateCustomer(edited)) {
                loadCustomers();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que el correo no esté registrado en otro cliente.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onDelete() {
        if (!Session.can(Resource.CUSTOMERS, Action.DELETE)) return;
        Customers selected = customersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Eliminar", "Selecciona un cliente de la tabla.");
            return;
        }

        ButtonType eliminar = new ButtonType("Eliminar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Eliminar al cliente \"" + selected.getFullName() + "\"? Esta acción no se puede deshacer.",
                eliminar, cancelar);
        confirm.setTitle("Eliminar cliente");
        confirm.setHeaderText(null);
        Window owner = getWindow();
        if (owner != null) confirm.initOwner(owner);

        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != eliminar) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new CustomersDAO(con).deleteCustomer(selected.getCustomer_id())) {
                loadCustomers();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo eliminar",
                        "El cliente tiene ventas registradas. Si ya no compra, mejor márcalo como inactivo.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onRefresh() {
        loadCustomers();
    }

    // ---------------------- Formulario ----------------------

    /** Abre el formulario (customer == null -> nuevo). Devuelve el cliente capturado o null si cancelaron. */
    private Customers showForm(Customers customer) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(VIEW_PATH + "view-form-customer.fxml"));
            Parent root = loader.load();

            CustomerFormController form = loader.getController();
            form.setCustomer(customer);

            Stage dialog = new Stage();
            Window owner = getWindow();
            if (owner != null) dialog.initOwner(owner);
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(customer == null ? "Nuevo cliente" : "Modificar cliente");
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
        return customersTable.getScene() != null ? customersTable.getScene().getWindow() : null;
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
