package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.model.Customers;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.time.LocalDate;

public class CustomerFormController {

    @FXML private Label titleLabel;
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private TextField addressField;
    @FXML private DatePicker registrationDatePicker;
    @FXML private CheckBox activeCheck;
    @FXML private Label errorLabel;

    private Customers original;   // null = cliente nuevo
    private Customers result;     // null = cancelado

    /** Llamar antes de mostrar la ventana. customer == null -> modo "Nuevo". */
    public void setCustomer(Customers customer) {
        this.original = customer;

        if (customer == null) {
            titleLabel.setText("Nuevo cliente");
            registrationDatePicker.setValue(LocalDate.now());
            return;
        }

        titleLabel.setText("Modificar cliente");
        firstNameField.setText(customer.getFirst_name());
        lastNameField.setText(customer.getLast_name());
        emailField.setText(customer.getEmail() == null ? "" : customer.getEmail());
        phoneField.setText(customer.getPhone() == null ? "" : customer.getPhone());
        addressField.setText(customer.getAddress() == null ? "" : customer.getAddress());
        activeCheck.setSelected(customer.getIs_active() == 1);

        try {
            registrationDatePicker.setValue(LocalDate.parse(customer.getRegistration_date().substring(0, 10)));
        } catch (Exception e) {
            registrationDatePicker.setValue(LocalDate.now());
        }
    }

    public Customers getResult() {
        return result;
    }

    @FXML
    private void onSave() {
        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String email = emailField.getText().trim();
        String phone = phoneField.getText().trim();
        String address = addressField.getText().trim();
        LocalDate registrationDate = registrationDatePicker.getValue();

        if (firstName.isEmpty()) { showError("Escribe el nombre."); return; }
        if (firstName.length() > 60) { showError("El nombre no puede tener más de 60 caracteres."); return; }
        if (lastName.isEmpty()) { showError("Escribe el apellido."); return; }
        if (lastName.length() > 60) { showError("El apellido no puede tener más de 60 caracteres."); return; }
        if (!email.isEmpty()) {
            if (email.length() > 100) { showError("El correo no puede tener más de 100 caracteres."); return; }
            if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) { showError("El correo no es válido."); return; }
        }
        if (phone.length() > 15) { showError("El teléfono no puede tener más de 15 caracteres."); return; }
        if (address.length() > 200) { showError("La dirección no puede tener más de 200 caracteres."); return; }
        if (registrationDate == null) { showError("Selecciona la fecha de registro."); return; }

        // email es UNIQUE: se guarda NULL (no cadena vacía) cuando no se captura
        Customers customer = new Customers(firstName, lastName,
                email.isEmpty() ? null : email,
                phone.isEmpty() ? null : phone,
                address.isEmpty() ? null : address,
                registrationDate.toString(), activeCheck.isSelected() ? 1 : 0);

        if (original != null) {
            customer.setCustomer_id(original.getCustomer_id());
        }

        result = customer;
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
        ((Stage) firstNameField.getScene().getWindow()).close();
    }
}
