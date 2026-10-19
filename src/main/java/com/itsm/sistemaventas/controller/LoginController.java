package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.DAO.UsersDAO;
import com.itsm.sistemaventas.database.ConexionDB;
import com.itsm.sistemaventas.model.Users;
import com.itsm.sistemaventas.security.Role;
import com.itsm.sistemaventas.security.Session;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.PreparedStatement;

public class LoginController {

    // TEMPORAL (solo mientras se trabaja el diseño): con true se entra a la ventana principal
    // sin validar usuario/contraseña y sin conectarse a la BD. Poner en false para volver al login real.
    private static final boolean MODO_DISENO = false;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private TextField passwordVisibleField;   // misma contraseña, en texto visible (botón Mostrar/Ocultar)
    @FXML private Button togglePasswordButton;
    @FXML private Label errorLabel;
    @FXML private Button loginButton;

    @FXML
    public void initialize() {
        passwordVisibleField.textProperty().bindBidirectional(passwordField.textProperty());
    }

    @FXML
    private void onTogglePassword() {
        boolean show = !passwordVisibleField.isVisible();
        passwordVisibleField.setVisible(show);
        passwordVisibleField.setManaged(show);
        passwordField.setVisible(!show);
        passwordField.setManaged(!show);
        togglePasswordButton.setText(show ? "Ocultar" : "Mostrar");

        TextField active = show ? passwordVisibleField : passwordField;
        active.requestFocus();
        active.positionCaret(active.getText().length());
    }

    @FXML
    private void onLogin() {
        // TEMPORAL: acceso directo para ver el diseño (ver MODO_DISENO)
        if (MODO_DISENO) {
            String name = usernameField.getText().trim();
            Session.start(0, 0, name.isEmpty() ? "admin" : name, "admin");
            openMainWindow(name.isEmpty() ? "admin" : name, "admin");
            return;
        }

        String username = usernameField.getText().trim();
        String password = passwordField.getText();

        if (username.isEmpty() || password.isEmpty()) {
            showError("Ingresa tu usuario y contraseña.");
            return;
        }

        Users user;
        try (Connection con = ConexionDB.getLoginConnection()) {
            UsersDAO dao = new UsersDAO(con);
            user = dao.login(username, password);

            if (user != null) {
                try (PreparedStatement ps = con.prepareStatement("SET @app_user = ?")) {
                    ps.setString(1, user.getUsername());
                    ps.executeUpdate();
                }
                dao.updateLastLogin(user.getUser_id());
            }
        } catch (SQLException e) {
            e.printStackTrace();
            showError("No se pudo conectar a la base de datos.");
            return;
        }

        if (user == null) {
            showError("Usuario o contraseña incorrectos.");
            return;
        }

        // Un rol desconocido no tiene permisos ni usuario de BD: no se deja entrar
        if (Role.fromDb(user.getRole()) == null) {
            showError("Tu usuario tiene un rol no válido. Contacta al administrador.");
            return;
        }

        // La sesión se guarda ANTES de abrir la ventana principal: ConexionDB la usa para elegir
        // el usuario de BD del rol, y MainController la consulta al cargar.
        Session.start(user.getUser_id(), user.getEmployee_id(), user.getUsername(), user.getRole());

        openMainWindow(user.getUsername(), user.getRole());
    }

    private void openMainWindow(String username, String role) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/itsm/sistemaventas/view/view-main.fxml"));
            Parent root = loader.load();

            MainController controller = loader.getController();
            controller.setUser(username, role);

            Stage stage = (Stage) loginButton.getScene().getWindow();
            stage.setScene(new Scene(root, 1100, 680));
            stage.setTitle("Sistema de Ventas");
            stage.setMinWidth(900);
            stage.setMinHeight(560);
            stage.centerOnScreen();
        } catch (IOException e) {
            e.printStackTrace();
            showError("No se pudo abrir la ventana principal.");
        }
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }
}