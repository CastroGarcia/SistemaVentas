package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.model.Users;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

public class UserFormController {

    @FXML private Label titleLabel;
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private ComboBox<String> roleCombo;
    @FXML private TextField employeeIdField;
    @FXML private CheckBox activeCheck;
    @FXML private Label errorLabel;

    private Users original;   // null = usuario nuevo
    private Users result;     // null = cancelado

    @FXML
    public void initialize() {
        roleCombo.getItems().addAll("admin", "seller", "warehouse", "manager", "viewer");
    }

    /** Llamar antes de mostrar la ventana. user == null -> modo "Nuevo". */
    public void setUser(Users user) {
        this.original = user;

        if (user == null) {
            titleLabel.setText("Nuevo usuario");
            return;
        }

        titleLabel.setText("Modificar usuario");
        usernameField.setText(user.getUsername());
        passwordField.setPromptText("Dejar vacío para no cambiarla");
        if (!roleCombo.getItems().contains(user.getRole())) {
            roleCombo.getItems().add(user.getRole());
        }
        roleCombo.setValue(user.getRole());
        employeeIdField.setText(String.valueOf(user.getEmployee_id()));
        activeCheck.setSelected(user.getIs_active() == 1);
    }

    public Users getResult() {
        return result;
    }

    @FXML
    private void onSave() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        String role = roleCombo.getValue();
        String employeeText = employeeIdField.getText().trim();

        if (username.isEmpty()) { showError("Escribe el nombre de usuario."); return; }
        if (username.length() > 40) { showError("El usuario no puede tener más de 40 caracteres."); return; }
        if (original == null && password.isEmpty()) { showError("Escribe una contraseña."); return; }
        if (role == null) { showError("Selecciona un rol."); return; }

        int employeeId;
        try {
            employeeId = Integer.parseInt(employeeText);
            if (employeeId <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            showError("El ID del empleado debe ser un número mayor a 0.");
            return;
        }

        Users user = new Users(username, password, role, activeCheck.isSelected() ? 1 : 0, employeeId);

        if (original != null) {
            user.setUser_id(original.getUser_id());
            if (password.isEmpty()) {
                user.setPassword(original.getPassword());   // conserva la contraseña actual
            }
        }

        result = user;
        closeWindow();
    }

    @FXML
    private void onCancel() {
        result = null;
        closeWindow();
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void closeWindow() {
        ((Stage) usernameField.getScene().getWindow()).close();
    }
}
