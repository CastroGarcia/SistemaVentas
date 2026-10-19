package com.itsm.sistemaventas.security;

/** Roles tal como están guardados en users.role (en minúsculas). */
public enum Role {
    ADMIN("Administrador"),
    SELLER("Vendedor"),
    WAREHOUSE("Almacén"),
    MANAGER("Gerente"),
    VIEWER("Consulta");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    /** Nombre en español para mostrar en pantalla. */
    public String getLabel() {
        return label;
    }

    /** Clave del perfil de BD en db.properties (admin, seller, warehouse, manager, viewer). */
    public String dbKey() {
        return name().toLowerCase();
    }

    /** Convierte el texto de la BD ("admin", "seller"...) al enum. Devuelve null si no existe. */
    public static Role fromDb(String value) {
        if (value == null) return null;
        try {
            return Role.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
