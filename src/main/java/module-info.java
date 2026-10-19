module com.itsm.sistemaventas {
    requires javafx.controls;
    requires javafx.fxml;

    requires java.sql;
    requires mysql.connector.j;
    requires jbcrypt;

    requires org.controlsfx.controls;
    requires net.synedra.validatorfx;
    requires org.kordamp.ikonli.javafx;

    opens com.itsm.sistemaventas to javafx.fxml;
    opens com.itsm.sistemaventas.controller to javafx.fxml;
    exports com.itsm.sistemaventas;
    exports com.itsm.sistemaventas.database;
}