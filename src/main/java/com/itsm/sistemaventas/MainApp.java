package com.itsm.sistemaventas;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;

public class MainApp extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/com/itsm/sistemaventas/view/view-login.fxml"));
        Scene scene = new Scene(loader.load(), 1000, 640);
        stage.getIcons().add(new Image(
                MainApp.class.getResourceAsStream("/com/itsm/sistemaventas/images/app-icon.png")));
        stage.setTitle("Login");
        stage.setScene(scene);
        stage.show();
    }
}