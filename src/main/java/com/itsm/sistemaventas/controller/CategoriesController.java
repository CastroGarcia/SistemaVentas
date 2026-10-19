package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.CategoriesDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Session;
import com.itsm.sistemaventas.security.UiGuard;
import com.itsm.sistemaventas.model.Categories;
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

public class CategoriesController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private Label countLabel;
    @FXML private TextField searchField;
    @FXML private Button newButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private TableView<Categories> categoriesTable;
    @FXML private TableColumn<Categories, Integer> idColumn;
    @FXML private TableColumn<Categories, String> nameColumn;
    @FXML private TableColumn<Categories, String> descriptionColumn;
    @FXML private TableColumn<Categories, String> activeColumn;
    @FXML private TableColumn<Categories, String> createdColumn;

    private final ObservableList<Categories> masterData = FXCollections.observableArrayList();
    private FilteredList<Categories> filteredData;
    private final Label placeholder = new Label("Cargando...");

    @FXML
    public void initialize() {
        UiGuard.applyCrud(Resource.CATEGORIES, newButton, editButton, deleteButton);
        idColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getCategory_id()));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getName()));
        descriptionColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(dash(c.getValue().getDescription())));
        activeColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().getIs_active() == 1 ? "Activa" : "Inactiva"));
        createdColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(formatDate(c.getValue().getCreated_at())));

        filteredData = new FilteredList<>(masterData, c -> true);
        SortedList<Categories> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(categoriesTable.comparatorProperty());
        categoriesTable.setItems(sortedData);
        categoriesTable.setPlaceholder(placeholder);

        filteredData.addListener((ListChangeListener<Categories>) c -> updateCount());
        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        // Doble clic en una fila = Modificar
        categoriesTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && categoriesTable.getSelectionModel().getSelectedItem() != null) {
                onEdit();
            }
        });

        loadCategories();
    }

    // ---------------------- Carga y filtro ----------------------

    private void loadCategories() {
        placeholder.setText("Cargando...");

        Task<List<Categories>> task = new Task<>() {
            @Override
            protected List<Categories> call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    return new CategoriesDAO(con).getAllCategories();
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
            String estado = c.getIs_active() == 1 ? "activa" : "inactiva";
            return String.valueOf(c.getCategory_id()).contains(query)
                    || c.getName().toLowerCase().contains(query)
                    || (c.getDescription() != null && c.getDescription().toLowerCase().contains(query))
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

    private String formatDate(String raw) {
        if (raw == null || raw.isBlank()) return "—";
        return raw.length() >= 16 ? raw.substring(0, 16) : raw;   // yyyy-MM-dd HH:mm
    }

    // ---------------------- Botones ----------------------

    @FXML
    private void onNew() {
        if (!Session.can(Resource.CATEGORIES, Action.CREATE)) return;
        Categories newCategory = showForm(null);
        if (newCategory == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new CategoriesDAO(con).registerCategory(newCategory)) {
                loadCategories();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que no exista ya una categoría con ese nombre.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onEdit() {
        if (!Session.can(Resource.CATEGORIES, Action.UPDATE)) return;
        Categories selected = categoriesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Modificar", "Selecciona una categoría de la tabla.");
            return;
        }

        Categories edited = showForm(selected);
        if (edited == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new CategoriesDAO(con).updateCategory(edited)) {
                loadCategories();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que no exista ya otra categoría con ese nombre.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onDelete() {
        if (!Session.can(Resource.CATEGORIES, Action.DELETE)) return;
        Categories selected = categoriesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Eliminar", "Selecciona una categoría de la tabla.");
            return;
        }

        ButtonType eliminar = new ButtonType("Eliminar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Eliminar la categoría \"" + selected.getName() + "\"? Esta acción no se puede deshacer.",
                eliminar, cancelar);
        confirm.setTitle("Eliminar categoría");
        confirm.setHeaderText(null);
        Window owner = getWindow();
        if (owner != null) confirm.initOwner(owner);

        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != eliminar) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new CategoriesDAO(con).deleteCategory(selected.getCategory_id())) {
                loadCategories();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo eliminar",
                        "La categoría tiene productos asignados. "
                                + "Reasigna o elimina esos productos primero, o márcala como inactiva.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onRefresh() {
        loadCategories();
    }

    // ---------------------- Formulario ----------------------

    /** Abre el formulario (category == null -> nueva). Devuelve la categoría capturada o null si cancelaron. */
    private Categories showForm(Categories category) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(VIEW_PATH + "view-form-category.fxml"));
            Parent root = loader.load();

            CategoryFormController form = loader.getController();
            form.setCategory(category);

            Stage dialog = new Stage();
            Window owner = getWindow();
            if (owner != null) dialog.initOwner(owner);
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(category == null ? "Nueva categoría" : "Modificar categoría");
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
        return categoriesTable.getScene() != null ? categoriesTable.getScene().getWindow() : null;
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
