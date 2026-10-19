package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.CategoriesDAO;
import com.itsm.sistemaventas.DAO.ProductsDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Session;
import com.itsm.sistemaventas.security.UiGuard;
import com.itsm.sistemaventas.model.Categories;
import com.itsm.sistemaventas.model.Products;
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
import javafx.scene.control.TableCell;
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

public class ProductsController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private Label countLabel;
    @FXML private TextField searchField;
    @FXML private Button newButton;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private TableView<Products> productsTable;
    @FXML private TableColumn<Products, Integer> idColumn;
    @FXML private TableColumn<Products, String> codeColumn;
    @FXML private TableColumn<Products, String> nameColumn;
    @FXML private TableColumn<Products, String> categoryColumn;
    @FXML private TableColumn<Products, String> priceColumn;
    @FXML private TableColumn<Products, Integer> stockColumn;
    @FXML private TableColumn<Products, Integer> minStockColumn;
    @FXML private TableColumn<Products, String> activeColumn;

    private final ObservableList<Products> masterData = FXCollections.observableArrayList();
    private FilteredList<Products> filteredData;
    private final Label placeholder = new Label("Cargando...");

    @FXML
    public void initialize() {
        UiGuard.applyCrud(Resource.PRODUCTS, newButton, editButton, deleteButton);
        idColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getProduct_id()));
        codeColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCode()));
        nameColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getName()));
        categoryColumn.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().getCategory_name()));
        priceColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(String.format("$%,.2f", c.getValue().getUnit_price())));
        stockColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getStock()));
        minStockColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().getMin_stock()));
        activeColumn.setCellValueFactory(c ->
                new ReadOnlyStringWrapper(c.getValue().getIs_active() == 1 ? "Activo" : "Inactivo"));

        // Stock en rojo cuando está en o por debajo del mínimo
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
                boolean low = p != null && p.getStock() <= p.getMin_stock();
                setStyle(low ? "-fx-text-fill: #d64545; -fx-font-weight: bold;" : "");
            }
        });

        filteredData = new FilteredList<>(masterData, p -> true);
        SortedList<Products> sortedData = new SortedList<>(filteredData);
        sortedData.comparatorProperty().bind(productsTable.comparatorProperty());
        productsTable.setItems(sortedData);
        productsTable.setPlaceholder(placeholder);

        filteredData.addListener((ListChangeListener<Products>) c -> updateCount());
        searchField.textProperty().addListener((obs, oldText, newText) -> applyFilter(newText));

        // Doble clic en una fila = Modificar
        productsTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && productsTable.getSelectionModel().getSelectedItem() != null) {
                onEdit();
            }
        });

        loadProducts();
    }

    // ---------------------- Carga y filtro ----------------------

    private void loadProducts() {
        placeholder.setText("Cargando...");

        Task<List<Products>> task = new Task<>() {
            @Override
            protected List<Products> call() throws Exception {
                try (Connection con = ConexionDB.getConnection()) {
                    return new ProductsDAO(con).getAllProducts();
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

        filteredData.setPredicate(p -> {
            if (query.isEmpty()) return true;
            String estado = p.getIs_active() == 1 ? "activo" : "inactivo";
            return String.valueOf(p.getProduct_id()).contains(query)
                    || p.getCode().toLowerCase().contains(query)
                    || p.getName().toLowerCase().contains(query)
                    || p.getCategory_name().toLowerCase().contains(query)
                    || (p.getDescription() != null && p.getDescription().toLowerCase().contains(query))
                    || estado.contains(query);
        });
        updateCount();
    }

    private void updateCount() {
        int n = filteredData.size();
        countLabel.setText(n == 1 ? "1 registro" : n + " registros");
    }

    // ---------------------- Botones ----------------------

    @FXML
    private void onNew() {
        if (!Session.can(Resource.PRODUCTS, Action.CREATE)) return;
        List<Categories> categories = loadCategoriesForForm();
        if (categories == null) return;

        if (categories.stream().noneMatch(c -> c.getIs_active() == 1)) {
            showAlert(Alert.AlertType.INFORMATION, "Nuevo producto",
                    "Primero crea al menos una categoría activa.");
            return;
        }

        Products newProduct = showForm(null, categories);
        if (newProduct == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new ProductsDAO(con).registerProduct(newProduct)) {
                loadProducts();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que el código no esté repetido en otro producto.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onEdit() {
        if (!Session.can(Resource.PRODUCTS, Action.UPDATE)) return;
        Products selected = productsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Modificar", "Selecciona un producto de la tabla.");
            return;
        }

        List<Categories> categories = loadCategoriesForForm();
        if (categories == null) return;

        Products edited = showForm(selected, categories);
        if (edited == null) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new ProductsDAO(con).updateProduct(edited)) {
                loadProducts();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo guardar",
                        "Verifica que el código no esté repetido en otro producto.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onDelete() {
        if (!Session.can(Resource.PRODUCTS, Action.DELETE)) return;
        Products selected = productsTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert(Alert.AlertType.INFORMATION, "Eliminar", "Selecciona un producto de la tabla.");
            return;
        }

        ButtonType eliminar = new ButtonType("Eliminar", ButtonBar.ButtonData.OK_DONE);
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "¿Eliminar el producto \"" + selected.getName() + "\"? Esta acción no se puede deshacer.",
                eliminar, cancelar);
        confirm.setTitle("Eliminar producto");
        confirm.setHeaderText(null);
        Window owner = getWindow();
        if (owner != null) confirm.initOwner(owner);

        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != eliminar) return;

        try (Connection con = ConexionDB.getConnection()) {
            if (new ProductsDAO(con).deleteProduct(selected.getProduct_id())) {
                loadProducts();
            } else {
                showAlert(Alert.AlertType.ERROR, "No se pudo eliminar",
                        "El producto aparece en alguna venta. Si ya no se vende, mejor márcalo como inactivo.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
        }
    }

    @FXML
    private void onRefresh() {
        loadProducts();
    }

    // ---------------------- Formulario ----------------------

    /** Lee las categorías para el combo del formulario. Devuelve null si falla la conexión. */
    private List<Categories> loadCategoriesForForm() {
        try (Connection con = ConexionDB.getConnection()) {
            return new CategoriesDAO(con).getAllCategories();
        } catch (SQLException e) {
            e.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Error", "No se pudo conectar a la base de datos.");
            return null;
        }
    }

    /** Abre el formulario (product == null -> nuevo). Devuelve el producto capturado o null si cancelaron. */
    private Products showForm(Products product, List<Categories> categories) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource(VIEW_PATH + "view-form-product.fxml"));
            Parent root = loader.load();

            ProductFormController form = loader.getController();
            form.setData(product, categories);

            Stage dialog = new Stage();
            Window owner = getWindow();
            if (owner != null) dialog.initOwner(owner);
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(product == null ? "Nuevo producto" : "Modificar producto");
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
