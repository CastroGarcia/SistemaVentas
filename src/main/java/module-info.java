module com.itsm.sistemaventas {
    requires javafx.controls;
    requires javafx.fxml;

    requires org.controlsfx.controls;
    requires net.synedra.validatorfx;
    requires org.kordamp.ikonli.javafx;

    opens com.itsm.sistemaventas to javafx.fxml;
    exports com.itsm.sistemaventas;
}