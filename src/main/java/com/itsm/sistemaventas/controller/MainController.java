package com.itsm.sistemaventas.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.IOException;
import java.net.URL;

public class MainController {

    private static final String VIEW_PATH = "/com/itsm/sistemaventas/view/";

    @FXML private ToggleGroup navGroup;
    @FXML private StackPane contentArea;
    @FXML private Label avatarLabel;
    @FXML private Label userNameLabel;
    @FXML private Label userRoleLabel;

    private int employeeId = 0;   // empleado del usuario con sesión iniciada (el vendedor)

    @FXML
    public void initialize() {
        // Evita que al pulsar el botón activo se quede sin selección
        navGroup.selectedToggleProperty().addListener((obs, oldToggle, newToggle) -> {
            if (newToggle == null && oldToggle != null) {
                oldToggle.setSelected(true);
            }
        });

        loadSection("home");
    }

    /** Lo llama LoginController después de iniciar sesión. */
    public void setUser(String username, String role, int employeeId) {
        this.employeeId = employeeId;
        userNameLabel.setText(username);
        userRoleLabel.setText(role);
        avatarLabel.setText(username.isEmpty() ? "?" : username.substring(0, 1).toUpperCase());
    }

    @FXML
    private void onNavigate(ActionEvent event) {
        ToggleButton button = (ToggleButton) event.getSource();
        loadSection((String) button.getUserData());
    }

    /**
     * Carga /view/view-{section}.fxml en el área central.
     * Si todavía no existe ese archivo, muestra un marcador de posición.
     */
    private void loadSection(String section) {
        Node content;
        URL url = getClass().getResource(VIEW_PATH + "view-" + section + ".fxml");

        if (url == null) {
            content = buildPlaceholder(section);
        } else {
            try {
                FXMLLoader loader = new FXMLLoader(url);
                content = loader.load();

                // La pantalla de caja necesita saber quién es el vendedor
                Object controller = loader.getController();
                if (controller instanceof PosController pos) {
                    pos.setSeller(employeeId, userNameLabel.getText());
                }
            } catch (IOException e) {
                e.printStackTrace();
                content = buildPlaceholder(section);
            }
        }
        contentArea.getChildren().setAll(content);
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
            case "pos" -> "Vender";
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
        try {
            Parent root = FXMLLoader.load(getClass().getResource(VIEW_PATH + "view-login.fxml"));
            Stage stage = (Stage) contentArea.getScene().getWindow();
            stage.setScene(new Scene(root, 460, 560));
            stage.setMinWidth(0);
            stage.setMinHeight(0);
            stage.sizeToScene();
            stage.centerOnScreen();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
