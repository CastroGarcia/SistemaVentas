package com.itsm.sistemaventas.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class ConexionDB {

    // Datos de conexión a Aiven
    private static final String HOST = "sales-db-castro-be12.h.aivencloud.com";
    private static final String PUERTO = "13386";
    private static final String BD = "sales_system";
    private static final String USUARIO = "avnadmin";
    private static final String PASSWORD = "AVNS_X4XuPw8w1f7Fjl3_mcy";

    // Construcción de la URL de conexión usando SSL (requerido por Aiven)
    private static final String URL = "jdbc:mysql://" + HOST + ":" + PUERTO + "/" + BD + "?sslMode=REQUIRED";

    // Devuelve una conexión nueva
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USUARIO, PASSWORD);
    }

    public static void main(String[] args) {
        System.out.println("Intentando conectar a la base de datos...");

        try (Connection conexion = getConnection()) {
            if (conexion != null && !conexion.isClosed()) {
                System.out.println("Conectado a la base de datos " + BD);
            }
        } catch (SQLException e) {
            System.out.println("Error al conectar a la base de datos " + BD);
            System.out.println("Mensaje: " + e.getMessage());
            System.out.println("Codigo de error SQL: " + e.getErrorCode());
        }
    }

}
