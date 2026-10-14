package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.model.Products;
import com.itsm.sistemaventas.model.SaleDetails;
import javafx.fxml.FXML;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public class SaleDetailFormController {

    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");   // DECIMAL(10,2)

    @FXML private Label titleLabel;
    @FXML private TextField saleIdField;
    @FXML private ComboBox<Products> productCombo;
    @FXML private TextField quantityField;
    @FXML private TextField priceField;
    @FXML private Label infoLabel;
    @FXML private Label errorLabel;

    private SaleDetails original;   // null = detalle nuevo
    private SaleDetails result;     // null = cancelado

    @FXML
    public void initialize() {
        productCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Products p) {
                return p == null ? "" : p.getCode() + " – " + p.getName() + "  (stock: " + p.getStock() + ")";
            }

            @Override
            public Products fromString(String s) {
                return null;
            }
        });

        // Al elegir un producto en modo "Nuevo", se sugiere su precio actual
        productCombo.valueProperty().addListener((obs, oldP, newP) -> {
            if (original == null && newP != null) {
                priceField.setText(newP.getUnit_price().toPlainString());
            }
        });
    }

    /**
     * Llamar antes de mostrar la ventana. detail == null -> modo "Nuevo".
     * En "Nuevo" solo se ofrecen productos activos; al modificar se muestra el producto actual.
     */
    public void setData(SaleDetails detail, List<Products> products) {
        this.original = detail;

        for (Products p : products) {
            boolean isCurrent = detail != null && p.getProduct_id() == detail.getProduct_id();
            if (p.getIs_active() == 1 || isCurrent) {
                productCombo.getItems().add(p);
            }
        }

        if (detail == null) {
            titleLabel.setText("Nuevo detalle de venta");
            infoLabel.setText("El stock del producto y el total de la venta se actualizan automáticamente.");
            return;
        }

        titleLabel.setText("Modificar detalle de venta");
        saleIdField.setText(String.valueOf(detail.getSale_id()));
        quantityField.setText(String.valueOf(detail.getQuantity()));
        priceField.setText(detail.getUnit_price().toPlainString());

        productCombo.getItems().stream()
                .filter(p -> p.getProduct_id() == detail.getProduct_id())
                .findFirst()
                .ifPresent(productCombo::setValue);

        // La venta y el producto no se pueden cambiar (ver SaleDetailsDAO.updateSaleDetail)
        saleIdField.setDisable(true);
        productCombo.setDisable(true);
        infoLabel.setText("Solo se puede cambiar la cantidad y el precio. Para otro producto o venta, "
                + "elimina este detalle y crea uno nuevo.");
    }

    public SaleDetails getResult() {
        return result;
    }

    @FXML
    private void onSave() {
        Products product = productCombo.getValue();

        int saleId;
        try {
            saleId = Integer.parseInt(saleIdField.getText().trim());
            if (saleId <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            showError("El ID de la venta debe ser un número mayor a 0.");
            return;
        }

        if (product == null) { showError("Selecciona un producto."); return; }

        int quantity;
        try {
            quantity = Integer.parseInt(quantityField.getText().trim());
            if (quantity <= 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            showError("La cantidad debe ser un entero mayor a 0.");
            return;
        }

        BigDecimal price;
        try {
            price = new BigDecimal(priceField.getText().trim().replace(",", "")).setScale(2, RoundingMode.HALF_UP);
            if (price.signum() < 0 || price.compareTo(MAX_PRICE) > 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            showError("El precio debe ser un número válido mayor o igual a 0.");
            return;
        }

        // Validación de stock (el trigger solo valida al insertar, no al modificar)
        int extra = original == null ? quantity : quantity - original.getQuantity();
        if (extra > product.getStock()) {
            showError("Stock insuficiente. Disponible: " + product.getStock() + ".");
            return;
        }

        SaleDetails detail = new SaleDetails(saleId, product.getProduct_id(), quantity, price);

        if (original != null) {
            detail.setSale_detail_id(original.getSale_detail_id());
        }

        result = detail;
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
        ((Stage) saleIdField.getScene().getWindow()).close();
    }
}
