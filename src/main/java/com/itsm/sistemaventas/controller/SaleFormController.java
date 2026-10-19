package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.model.Customers;
import com.itsm.sistemaventas.model.Employees;
import com.itsm.sistemaventas.model.Sales;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.util.List;

public class SaleFormController {

    @FXML private Label titleLabel;
    @FXML private ComboBox<Customers> customerCombo;
    @FXML private ComboBox<Employees> employeeCombo;
    @FXML private ComboBox<String> statusCombo;
    @FXML private ComboBox<String> paymentCombo;
    @FXML private Label infoLabel;
    @FXML private Label errorLabel;

    private Sales original;   // null = venta nueva
    private Sales result;     // null = cancelado

    @FXML
    public void initialize() {
        customerCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Customers c) {
                return c == null ? "" : c.getFullName();
            }

            @Override
            public Customers fromString(String s) {
                return null;
            }
        });

        employeeCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Employees e) {
                return e == null ? "" : e.getFullName() + " (" + e.getPosition() + ")";
            }

            @Override
            public Employees fromString(String s) {
                return null;
            }
        });

        // Los combos guardan el valor del ENUM y muestran la etiqueta en español
        statusCombo.getItems().addAll(Sales.PENDING, Sales.PAID, Sales.CANCELLED);
        statusCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String s) {
                return Sales.statusLabel(s);
            }

            @Override
            public String fromString(String s) {
                return null;
            }
        });

        paymentCombo.getItems().addAll("cash", "card", "transfer", "other");
        paymentCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(String s) {
                return Sales.paymentLabel(s);
            }

            @Override
            public String fromString(String s) {
                return null;
            }
        });

        statusCombo.setValue(Sales.PENDING);
        paymentCombo.setValue("cash");
    }

    /**
     * Llamar antes de mostrar la ventana. sale == null -> modo "Nueva".
     * Solo se ofrecen clientes y empleados activos (más los actuales de la venta, aunque estén inactivos).
     */
    public void setData(Sales sale, List<Customers> customers, List<Employees> employees) {
        this.original = sale;

        for (Customers c : customers) {
            boolean isCurrent = sale != null && c.getCustomer_id() == sale.getCustomer_id();
            if (c.getIs_active() == 1 || isCurrent) customerCombo.getItems().add(c);
        }
        for (Employees e : employees) {
            boolean isCurrent = sale != null && e.getEmployee_id() == sale.getEmployee_id();
            if (e.getIs_active() == 1 || isCurrent) employeeCombo.getItems().add(e);
        }

        if (sale == null) {
            titleLabel.setText("Nueva venta");
            infoLabel.setText("La venta se crea vacía: agrega los productos en la sección \"Detalle de venta\". "
                    + "El total se calcula solo.");
            return;
        }

        titleLabel.setText("Modificar venta #" + sale.getSale_id());
        statusCombo.setValue(sale.getStatus());
        paymentCombo.setValue(sale.getPayment_method());

        customerCombo.getItems().stream()
                .filter(c -> c.getCustomer_id() == sale.getCustomer_id())
                .findFirst().ifPresent(customerCombo::setValue);
        employeeCombo.getItems().stream()
                .filter(e -> e.getEmployee_id() == sale.getEmployee_id())
                .findFirst().ifPresent(employeeCombo::setValue);

        if (Sales.CANCELLED.equals(sale.getStatus())) {
            // Reactivar una venta cancelada no volvería a descontar el stock que ya se devolvió
            statusCombo.setDisable(true);
            infoLabel.setText("Esta venta está cancelada y su stock ya se devolvió, por eso el estado no se puede cambiar.");
        } else {
            infoLabel.setText("Si la cancelas, el stock de sus productos se devuelve automáticamente "
                    + "y ya no podrás reactivarla.");
        }
    }

    public Sales getResult() {
        return result;
    }

    @FXML
    private void onSave() {
        Customers customer = customerCombo.getValue();
        Employees employee = employeeCombo.getValue();
        String status = statusCombo.getValue();
        String payment = paymentCombo.getValue();

        if (customer == null) { showError("Selecciona un cliente."); return; }
        if (employee == null) { showError("Selecciona un empleado."); return; }
        if (status == null) { showError("Selecciona el estado."); return; }
        if (payment == null) { showError("Selecciona la forma de pago."); return; }

        Sales sale = new Sales(customer.getCustomer_id(), employee.getEmployee_id(), status, payment);

        if (original != null) {
            sale.setSale_id(original.getSale_id());
        }

        result = sale;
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
        ((Stage) customerCombo.getScene().getWindow()).close();
    }
}
