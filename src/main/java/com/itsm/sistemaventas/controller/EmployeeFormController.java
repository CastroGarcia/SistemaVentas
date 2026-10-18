package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.model.Employees;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public class EmployeeFormController {

    private static final BigDecimal MAX_SALARY = new BigDecimal("99999999.99");   // DECIMAL(10,2)

    @FXML private Label titleLabel;
    @FXML private TextField firstNameField;
    @FXML private TextField lastNameField;
    @FXML private TextField positionField;
    @FXML private TextField phoneField;
    @FXML private TextField salaryField;
    @FXML private TextField emailField;
    @FXML private DatePicker hireDatePicker;
    @FXML private CheckBox activeCheck;
    @FXML private Label errorLabel;

    private Employees original;   // null = empleado nuevo
    private Employees result;     // null = cancelado

    /** Llamar antes de mostrar la ventana. employee == null -> modo "Nuevo". */
    public void setEmployee(Employees employee) {
        this.original = employee;

        if (employee == null) {
            titleLabel.setText("Nuevo empleado");
            hireDatePicker.setValue(LocalDate.now());
            return;
        }

        titleLabel.setText("Modificar empleado");
        firstNameField.setText(employee.getFirst_name());
        lastNameField.setText(employee.getLast_name());
        positionField.setText(employee.getPosition());
        phoneField.setText(employee.getPhone() == null ? "" : employee.getPhone());
        emailField.setText(employee.getEmail() == null ? "" : employee.getEmail());
        salaryField.setText(employee.getSalary() == null ? "" : employee.getSalary().toPlainString());
        activeCheck.setSelected(employee.getIs_active() == 1);

        try {
            hireDatePicker.setValue(LocalDate.parse(employee.getHire_date().substring(0, 10)));
        } catch (Exception e) {
            hireDatePicker.setValue(LocalDate.now());
        }
    }

    public Employees getResult() {
        return result;
    }

    @FXML
    private void onSave() {
        String firstName = firstNameField.getText().trim();
        String lastName = lastNameField.getText().trim();
        String position = positionField.getText().trim();
        String phone = phoneField.getText().trim();
        String email = emailField.getText().trim();
        String salaryText = salaryField.getText().trim().replace(",", "");
        LocalDate hireDate = hireDatePicker.getValue();

        if (firstName.isEmpty()) { showError("Escribe el nombre."); return; }
        if (firstName.length() > 60) { showError("El nombre no puede tener más de 60 caracteres."); return; }
        if (lastName.isEmpty()) { showError("Escribe el apellido."); return; }
        if (lastName.length() > 60) { showError("El apellido no puede tener más de 60 caracteres."); return; }
        if (position.isEmpty()) { showError("Escribe el puesto."); return; }
        if (position.length() > 50) { showError("El puesto no puede tener más de 50 caracteres."); return; }
        if (phone.length() > 15) { showError("El teléfono no puede tener más de 15 caracteres."); return; }
        if (!email.isEmpty()) {
            if (email.length() > 100) { showError("El correo no puede tener más de 100 caracteres."); return; }
            if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) { showError("El correo no es válido."); return; }
        }
        if (hireDate == null) { showError("Selecciona la fecha de contratación."); return; }

        BigDecimal salary = null;
        if (!salaryText.isEmpty()) {
            try {
                salary = new BigDecimal(salaryText).setScale(2, RoundingMode.HALF_UP);
                if (salary.signum() < 0 || salary.compareTo(MAX_SALARY) > 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                showError("El salario debe ser un número válido mayor o igual a 0.");
                return;
            }
        }

        // phone y email son opcionales: se guardan como NULL si están vacíos
        // (importante para email, que es UNIQUE: dos cadenas vacías chocarían)
        Employees employee = new Employees(firstName, lastName, position,
                phone.isEmpty() ? null : phone,
                email.isEmpty() ? null : email,
                hireDate.toString(), salary, activeCheck.isSelected() ? 1 : 0);

        if (original != null) {
            employee.setEmployee_id(original.getEmployee_id());
        }

        result = employee;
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
