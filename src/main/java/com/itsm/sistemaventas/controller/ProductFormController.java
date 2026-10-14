package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.model.Categories;
import com.itsm.sistemaventas.model.Products;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

public class ProductFormController {

    private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");   // DECIMAL(10,2)

    @FXML private Label titleLabel;
    @FXML private TextField codeField;
    @FXML private TextField nameField;
    @FXML private TextField descriptionField;
    @FXML private ComboBox<Categories> categoryCombo;
    @FXML private TextField priceField;
    @FXML private TextField stockField;
    @FXML private TextField minStockField;
    @FXML private CheckBox activeCheck;
    @FXML private Label errorLabel;

    private Products original;   // null = producto nuevo
    private Products result;     // null = cancelado

    @FXML
    public void initialize() {
        // El combo muestra el nombre de la categoría
        categoryCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Categories c) {
                return c == null ? "" : c.getName();
            }

            @Override
            public Categories fromString(String s) {
                return null;
            }
        });

        stockField.setText("0");
        minStockField.setText("5");
    }

    /**
     * Llamar antes de mostrar la ventana. product == null -> modo "Nuevo".
     * Solo se ofrecen las categorías activas (más la actual del producto, aunque esté inactiva).
     */
    public void setData(Products product, List<Categories> categories) {
        this.original = product;

        for (Categories c : categories) {
            boolean isCurrent = product != null && c.getCategory_id() == product.getCategory_id();
            if (c.getIs_active() == 1 || isCurrent) {
                categoryCombo.getItems().add(c);
            }
        }

        if (product == null) {
            titleLabel.setText("Nuevo producto");
            return;
        }

        titleLabel.setText("Modificar producto");
        codeField.setText(product.getCode());
        nameField.setText(product.getName());
        descriptionField.setText(product.getDescription() == null ? "" : product.getDescription());
        priceField.setText(product.getUnit_price().toPlainString());
        stockField.setText(String.valueOf(product.getStock()));
        minStockField.setText(String.valueOf(product.getMin_stock()));
        activeCheck.setSelected(product.getIs_active() == 1);

        categoryCombo.getItems().stream()
                .filter(c -> c.getCategory_id() == product.getCategory_id())
                .findFirst()
                .ifPresent(categoryCombo::setValue);
    }

    public Products getResult() {
        return result;
    }

    @FXML
    private void onSave() {
        String code = codeField.getText().trim();
        String name = nameField.getText().trim();
        String description = descriptionField.getText().trim();
        Categories category = categoryCombo.getValue();

        if (code.isEmpty()) { showError("Escribe el código del producto."); return; }
        if (code.length() > 50) { showError("El código no puede tener más de 50 caracteres."); return; }
        if (name.isEmpty()) { showError("Escribe el nombre del producto."); return; }
        if (name.length() > 100) { showError("El nombre no puede tener más de 100 caracteres."); return; }
        if (description.length() > 250) { showError("La descripción no puede tener más de 250 caracteres."); return; }
        if (category == null) { showError("Selecciona una categoría."); return; }

        BigDecimal price;
        try {
            price = new BigDecimal(priceField.getText().trim().replace(",", "")).setScale(2, RoundingMode.HALF_UP);
            if (price.signum() < 0 || price.compareTo(MAX_PRICE) > 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            showError("El precio debe ser un número válido mayor o igual a 0.");
            return;
        }

        int stock, minStock;
        try {
            stock = Integer.parseInt(stockField.getText().trim());
            if (stock < 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            showError("El stock debe ser un entero mayor o igual a 0.");
            return;
        }
        try {
            minStock = Integer.parseInt(minStockField.getText().trim());
            if (minStock < 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            showError("El stock mínimo debe ser un entero mayor o igual a 0.");
            return;
        }

        Products product = new Products(code, name, description.isEmpty() ? null : description,
                price, stock, minStock, category.getCategory_id(), activeCheck.isSelected() ? 1 : 0);

        if (original != null) {
            product.setProduct_id(original.getProduct_id());
        }

        result = product;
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
        ((Stage) codeField.getScene().getWindow()).close();
    }
}
