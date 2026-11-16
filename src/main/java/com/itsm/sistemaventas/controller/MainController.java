package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.security.Action;
import com.itsm.sistemaventas.security.Resource;
import com.itsm.sistemaventas.security.Role;
import com.itsm.sistemaventas.security.Session;
import com.itsm.sistemaventas.security.UiGuard;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;
import java.util.Optional;

public class MainController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private ToggleGroup navGroup;
    @FXML private StackPane contentArea;
    @FXML private Label avatarLabel;
    @FXML private Label userNameLabel;
    @FXML private Label userRoleLabel;

    @FXML
    public void initialize() {
        // Evita que al pulsar el botón activo se quede sin selección
        navGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                oldToggle.setSelected(true);
            }
        });

        // LoginController ya guardó la sesión: se ocultan las secciones que el rol no puede usar
        applyNavPermissions();

        loadSection("home");
    }

    /** Lo llama LoginController después de iniciar sesión. */
    public void setUser(String username, String role) {
        userNameLabel.setText(username);
        Role r = Session.getRole();
        userRoleLabel.setText(r != null ? r.getLabel() : role);
        avatarLabel.setText(username.isEmpty() ? "?" : username.substring(0, 1).toUpperCase());
    }

    // ---------------------- Permisos ----------------------

    /** ¿Puede el rol de la sesión abrir esta sección? (los nombres son los userData del menú) */
    private boolean canOpen(String section) {
        return switch (section) {
            case "home" -> true;
            // Vender registra venta + detalles, y necesita ver productos y clientes
            case "sell" -> Session.can(Resource.SALES, Action.CREATE)
                    && Session.can(Resource.SALE_DETAILS, Action.CREATE)
                    && Session.canAccess(Resource.PRODUCTS)
                    && Session.canAccess(Resource.CUSTOMERS);
            case "product" -> Session.canAccess(Resource.PRODUCTS);
            case "category" -> Session.canAccess(Resource.CATEGORIES);
            case "customer" -> Session.canAccess(Resource.CUSTOMERS);
            case "sale" -> Session.canAccess(Resource.SALES);
            case "sale-detail" -> Session.canAccess(Resource.SALE_DETAILS);
            case "employee" -> Session.canAccess(Resource.EMPLOYEES);
            case "user" -> Session.canAccess(Resource.USERS);
            default -> false;
        };
    }

    /** Oculta del menú lateral los botones de las secciones que el rol no tiene permitidas. */
    private void applyNavPermissions() {
        for (Toggle toggle : navGroup.getToggles()) {
            String section = (String) toggle.getUserData();
            UiGuard.showIf((Node) toggle, section != null && canOpen(section));
        }
    }

    /** Ajusta la pantalla de inicio: mensaje según el rol y solo las tarjetas permitidas. */
    private void applyHomePermissions(Node home) {
        Node subtitle = home.lookup("#homeSubtitle");
        if (subtitle instanceof Label label) {
            label.setText(homeMessage());
        }
        UiGuard.showIf(home.lookup("#cardProducts"), Session.canAccess(Resource.PRODUCTS));
        UiGuard.showIf(home.lookup("#cardCategories"), Session.canAccess(Resource.CATEGORIES));
        UiGuard.showIf(home.lookup("#cardCustomers"), Session.canAccess(Resource.CUSTOMERS));
        UiGuard.showIf(home.lookup("#cardSales"), Session.canAccess(Resource.SALES));
        UiGuard.showIf(home.lookup("#cardSaleDetails"), Session.canAccess(Resource.SALE_DETAILS));
        UiGuard.showIf(home.lookup("#cardEmployees"), Session.canAccess(Resource.EMPLOYEES));
        UiGuard.showIf(home.lookup("#cardUsers"), Session.canAccess(Resource.USERS));
    }

    private String homeMessage() {
        Role role = Session.getRole();
        if (role == null) return "";
        return switch (role) {
            case ADMIN -> "Tienes acceso total: administra usuarios, empleados, inventario y ventas.";
            case SELLER -> "Registra clientes y ventas, y consulta el catálogo de productos.";
            case WAREHOUSE -> "Administra el inventario: alta y edición de productos, y consulta de categorías.";
            case MANAGER -> "Consulta toda la operación, registra ventas y ajusta productos.";
            case VIEWER -> "Acceso de solo lectura: puedes consultar la información autorizada.";
        };
    }

    // ---------------------- Navegación ----------------------

    @FXML
    private void onNavigate(ActionEvent event) {
        ToggleButton button = (ToggleButton) event.getSource();
        loadSection((String) button.getUserData());
    }

    /**
     * Carga /view/view-{section}.fxml en el área central.
     * Si el rol no tiene permiso, muestra "Acceso denegado" y no carga la pantalla.
     * Si todavía no existe ese archivo, muestra un marcador de posición.
     */
    private void loadSection(String section) {
        if (!canOpen(section)) {
            contentArea.getChildren().setAll(buildDenied());
            return;
        }

        Node content;
        URL url = getClass().getResource(VIEW_PATH + "view-" + section + ".fxml");

        if (url == null) {
            content = buildPlaceholder(section);
        } else {
            try {
                content = FXMLLoader.load(url);
                if ("home".equals(section)) {
                    applyHomePermissions(content);
                }
            } catch (IOException e) {
                e.printStackTrace();
                content = buildPlaceholder(section);
            }
        }
        contentArea.getChildren().setAll(content);
    }

    private Node buildDenied() {
        Label title = new Label("Acceso denegado");
        title.getStyleClass().add("page-title");
        Label text = new Label("Tu rol no tiene permiso para usar esta sección.");
        text.getStyleClass().add("page-subtitle");

        VBox box = new VBox(8, title, text);
        box.setStyle("-fx-padding: 28 32;");
        return box;
    }

    private Node buildPlaceholder(String section) {
        Label title = new Label(formatTitle(section));
        title.getStyleClass().add("page-title");
        Label text = new Label("Esta sección aún está en construcción.");
        text.getStyleClass().add("page-subtitle");

        VBox box = new VBox(8, title, text);
        box.setStyle("-fx-padding: 28 32;");
        return box;
    }

    private String formatTitle(String section) {
        return switch (section) {
            case "home" -> "Inicio";
            case "sell" -> "Vender";
            case "product" -> "Productos";
            case "category" -> "Categorías";
            case "customer" -> "Clientes";
            case "sale" -> "Ventas";
            case "sale-detail" -> "Detalle de venta";
            case "employee" -> "Empleados";
            case "user" -> "Usuarios";
            default -> section;
        };
    }

    @FXML
    private void onLogout() {
        // Confirmación antes de cerrar sesión (Sí / No)
        ButtonType yes = new ButtonType("Sí", ButtonBar.ButtonData.YES);
        ButtonType no = new ButtonType("No", ButtonBar.ButtonData.NO);
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "¿Seguro que deseas cerrar sesión?", yes, no);
        confirm.setTitle("Cerrar sesión");
        confirm.setHeaderText(null);
        confirm.initOwner(contentArea.getScene().getWindow());

        Optional<ButtonType> answer = confirm.showAndWait();
        if (answer.isEmpty() || answer.get() != yes) return;   // No (o cerró el cuadro): se queda en la sesión

        try {
            Parent root = FXMLLoader.load(getClass().getResource(VIEW_PATH + "view-login.fxml"));
            Session.end();   // se borra el rol: ConexionDB vuelve al usuario de BD del login
            Stage stage = (Stage) contentArea.getScene().getWindow();
            stage.setScene(new Scene(root, 1000, 640));
            stage.setMinWidth(0);
            stage.setMinHeight(0);
            stage.sizeToScene();
            stage.centerOnScreen();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}