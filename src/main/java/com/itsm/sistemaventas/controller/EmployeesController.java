package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.EmployeesDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Session;
import com.itsm.sistemaventas.security.UiGuard;
import com.itsm.sistemaventas.model.Employees;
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

public class EmployeesController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private Label countLabel;
    @FXML private TextField searchField;
    @FXML private Button newButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private TableView<Employees> employeesTable;
    @FXML private TableColumn<Employees, Integer> idColumn;
    @FXML private TableColumn<Employees, String> nameColumn;
    @FXML private TableColumn<Employees, String> positionColumn;
    @FXML private TableColumn<Employees, String> phoneColumn;
    @FXML private TableColumn<Employees, String> emailColumn;
    @FXML private TableColumn<Employees, String> hireDateColumn;
    @FXML private TableColumn<Employees, String> salaryColumn;
    @FXML private TableColumn<Employees, String> activeColumn;

    private final ObservableList<Employees> masterData = FXCollections.observableArrayList();
    private FilteredList<Employees> filteredData;
    private final Label placeholder = new Label("Cargando...");

    @FXML
    public void initialize() {
        UiGuard.applyCrud(Resource.EMPLOYEES, newButton, editButton, deleteButton);
        idColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getEmployee_id()));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getFullName()));
        positionColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getPosition()));
        phoneColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(dash(c.getValue().getPhone())));
        emailColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(dash(c.getValue().getEmail())));
        hireDateColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(dash(c.getValue().getHire_date())));
        salaryColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatMoney(c.getValue())));
        activeColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().getIs_active() == 1 ? "Activo" : "Inactivo"));

        filteredData = new FilteredList<>(masterData, e -> true);
        SortedList<Employees> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(employeesTable.comparatorProperty());
        employeesTable.setItems(sortedData);
        employeesTable.setPlaceholder(placeholder);

        filteredData.addListener((ListChangeListener<Employees>) c -> updateCount());
        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        // Doble clic en una fila = Modificar
        employeesTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && employeesTable.getSelectionModel().getSelectedItem() != null) {
                onEdit();
            }
        });

        loadEmployees();
    }

    // ---------------------- Carga y filtro ----------------------

    private void loadEmployees() {
        placeholder.setText("Cargando...");

        Task<List<Employees>> task = new Task<>() {
            @Override
            protected List<Employees> call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    return new EmployeesDAO(con).getAllEmployees();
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

        filteredData.setPredicate(e -> {
            if (query.isEmpty()) return true;
            String estado = e.getIs_active() == 1 ? "activo" : "inactivo";
            return String.valueOf(e.getEmployee_id()).contains(query)
                    || e.getFullName().toLowerCase().contains(query)
                    || e.getPosition().toLowerCase().contains(query)
                    || (e.getPhone() != null && e.getPhone().toLowerCase().contains(query))
                    || (e.getEmail() != null && e.getEmail().toLowerCase().contains(query))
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

    private String formatMoney(Employees e) {
        return e.getSalary() == null ? "—" : String.format("$%,.2f", e.getSalary());
    }

    // ---------------------- Botones ----------------------

    @FXML
    private void onNew() {
        if (!Session.can(Resource.EMPLOYEES, Action.CREATE)) return;
        Employees newEmployee = showForm(null);
        if (newEmployee == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new EmployeesDAO(con).registerEmployee(newEmployee)) {
                loadEmployees();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que el correo no esté registrado en otro empleado.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onEdit() {
        if (!Session.can(Resource.EMPLOYEES, Action.UPDATE)) return;
        Employees selected = employeesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Modificar", "Selecciona un empleado de la tabla.");
            return;
        }

        Employees edited = showForm(selected);
        if (edited == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new EmployeesDAO(con).updateEmployee(edited)) {
                loadEmployees();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que el correo no esté registrado en otro empleado.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onDelete() {
        if (!Session.can(Resource.EMPLOYEES, Action.DELETE)) return;
        Employees selected = employeesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Eliminar", "Selecciona un empleado de la tabla.");
            return;
        }

        ButtonType eliminar = new ButtonType("Eliminar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Eliminar al empleado \"" + selected.getFullName() + "\"? Esta acción no se puede deshacer.",
                eliminar, cancelar);
        confirm.setTitle("Eliminar empleado");
        confirm.setHeaderText(null);
        Window owner = getWindow();
        if (owner != null) confirm.initOwner(owner);

        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != eliminar) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new EmployeesDAO(con).deleteEmployee(selected.getEmployee_id())) {
                loadEmployees();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo eliminar",
                        "El empleado tiene un usuario o ventas asociadas. "
                                + "Si ya no trabaja aquí, mejor márcalo como inactivo.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onRefresh() {
        loadEmployees();
    }

    // ---------------------- Formulario ----------------------

    /** Abre el formulario (employee == null -> nuevo). Devuelve el empleado capturado o null si cancelaron. */
    private Employees showForm(Employees employee) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(VIEW_PATH + "view-form-employee.fxml"));
            Parent root = loader.load();

            EmployeeFormController form = loader.getController();
            form.setEmployee(employee);

            Stage dialog = new Stage();
            Window owner = getWindow();
            if (owner != null) dialog.initOwner(owner);
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(employee == null ? "Nuevo empleado" : "Modificar empleado");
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
        return employeesTable.getScene() != null ? employeesTable.getScene().getWindow() : null;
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
