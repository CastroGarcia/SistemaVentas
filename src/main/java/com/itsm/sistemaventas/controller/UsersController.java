package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.UsersDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Session;
import com.itsm.sistemaventas.security.UiGuard;
import com.itsm.sistemaventas.model.Users;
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

public class UsersController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private Label countLabel;
    @FXML private TextField searchField;
    @FXML private Button newButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private TableView<Users> usersTable;
    @FXML private TableColumn<Users, Integer> idColumn;
    @FXML private TableColumn<Users, String> usernameColumn;
    @FXML private TableColumn<Users, String> roleColumn;
    @FXML private TableColumn<Users, String> activeColumn;
    @FXML private TableColumn<Users, Integer> employeeColumn;
    @FXML private TableColumn<Users, String> createdColumn;
    @FXML private TableColumn<Users, String> lastLoginColumn;

    private final ObservableList<Users> masterData = FXCollections.observableArrayList();
    private FilteredList<Users> filteredData;
    private final Label placeholder = new Label("Cargando...");

    @FXML
    public void initialize() {
        UiGuard.applyCrud(Resource.USERS, newButton, editButton, deleteButton);
        // Columnas (sin reflexión, así no hace falta tocar module-info)
        idColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getUser_id()));
        usernameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getUsername()));
        roleColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getRole()));
        activeColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().getIs_active() == 1 ? "Activo" : "Inactivo"));
        employeeColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getEmployee_id()));
        createdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatDate(c.getValue().getCreated_at())));
        lastLoginColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatDate(c.getValue().getLast_login())));

        // Filtro + ordenamiento (clic en el encabezado de una columna)
        filteredData = new FilteredList<>(masterData, u -> true);
        SortedList<Users> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(usersTable.comparatorProperty());
        usersTable.setItems(sortedData);
        usersTable.setPlaceholder(placeholder);

        filteredData.addListener((ListChangeListener<Users>) c -> updateCount());
        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        // Doble clic en una fila = Modificar
        usersTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && usersTable.getSelectionModel().getSelectedItem() != null) {
                onEdit();
            }
        });

        loadUsers();
    }

    // ---------------------- Carga y filtro ----------------------

    /** Lee los usuarios de la BD en un hilo aparte para no congelar la ventana. */
    private void loadUsers() {
        placeholder.setText("Cargando...");

        Task<List<Users>> task = new Task<>() {
            @Override
            protected List<Users> call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    return new UsersDAO(con).getAllUsers();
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

        filteredData.setPredicate(u -> {
            if (query.isEmpty()) return true;
            String estado = u.getIs_active() == 1 ? "activo" : "inactivo";
            return String.valueOf(u.getUser_id()).contains(query)
                    || u.getUsername().toLowerCase().contains(query)
                    || u.getRole().toLowerCase().contains(query)
                    || estado.contains(query)
                    || String.valueOf(u.getEmployee_id()).contains(query);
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
        if (!Session.can(Resource.USERS, Action.CREATE)) return;
        Users newUser = showForm(null);
        if (newUser == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new UsersDAO(con).registerUser(newUser)) {
                loadUsers();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que el nombre de usuario no exista ya, y que el empleado exista "
                                + "y no tenga otro usuario asignado.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onEdit() {
        if (!Session.can(Resource.USERS, Action.UPDATE)) return;
        Users selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Modificar", "Selecciona un usuario de la tabla.");
            return;
        }

        Users edited = showForm(selected);
        if (edited == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new UsersDAO(con).updateUser(edited)) {
                loadUsers();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que el nombre de usuario no esté repetido, y que el empleado exista "
                                + "y no tenga otro usuario asignado.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onDelete() {
        if (!Session.can(Resource.USERS, Action.DELETE)) return;
        Users selected = usersTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Eliminar", "Selecciona un usuario de la tabla.");
            return;
        }

        ButtonType eliminar = new ButtonType("Eliminar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Eliminar al usuario \"" + selected.getUsername() + "\"? Esta acción no se puede deshacer.",
                eliminar, cancelar);
        confirm.setTitle("Eliminar usuario");
        confirm.setHeaderText(null);
        Window owner = getWindow();
        if (owner != null) confirm.initOwner(owner);

        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != eliminar) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new UsersDAO(con).deleteUser(selected.getUser_id())) {
                loadUsers();
            } else {
                showAlert(Alert.AlertType.ERROR, "Error", "No se pudo eliminar el usuario.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onRefresh() {
        loadUsers();
    }

    // ---------------------- Formulario ----------------------

    /** Abre el formulario (user == null -> nuevo). Devuelve el usuario capturado o null si cancelaron. */
    private Users showForm(Users user) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(VIEW_PATH + "view-form-user.fxml"));
            Parent root = loader.load();

            UserFormController form = loader.getController();
            form.setUser(user);

            Stage dialog = new Stage();
            Window owner = getWindow();
            if (owner != null) dialog.initOwner(owner);
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(user == null ? "Nuevo usuario" : "Modificar usuario");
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
        return usersTable.getScene() != null ? usersTable.getScene().getWindow() : null;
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
