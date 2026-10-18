package com.itsm.sistemaventas.controller;

import com.itsm.sistemaventas.model.Categories;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

public class CategoryFormController {

    @FXML private Label titleLabel;
    @FXML private TextField nameField;
    @FXML private TextField descriptionField;
    @FXML private CheckBox activeCheck;
    @FXML private Label errorLabel;

    private Categories original;   // null = categoría nueva
    private Categories result;     // null = cancelado

    /** Llamar antes de mostrar la ventana. category == null -> modo "Nueva". */
    public void setCategory(Categories category) {
        this.original = category;

        if (category == null) {
            titleLabel.setText("Nueva categoría");
            return;
        }

        titleLabel.setText("Modificar categoría");
        nameField.setText(category.getName());
        descriptionField.setText(category.getDescription() == null ? "" : category.getDescription());
        activeCheck.setSelected(category.getIs_active() == 1);
    }

    public Categories getResult() {
        return result;
    }

    @FXML
    private void onSave() {
        String name = nameField.getText().trim();
        String description = descriptionField.getText().trim();

        if (name.isEmpty()) { showError("Escribe el nombre de la categoría."); return; }
        if (name.length() > 60) { showError("El nombre no puede tener más de 60 caracteres."); return; }
        if (description.length() > 200) { showError("La descripción no puede tener más de 200 caracteres."); return; }

        Categories category = new Categories(name, description.isEmpty() ? null : description,
                activeCheck.isSelected() ? 1 : 0);

        if (original != null) {
            category.setCategory_id(original.getCategory_id());
        }

        result = category;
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
        ((Stage) nameField.getScene().getWindow()).close();
    }
}
