package com.itsm.sistemaventas.model;

public class Categories {
    private int category_id, is_active;
    private String name, description, created_at, updated_at;

    public Categories() {
        category_id = 0;
        name = "";
        description = "";
        is_active = 1;
        created_at = "";
        updated_at = "";
    }

    // Constructor para registrar datos
    public Categories(String name, String description, int is_active) {
        setName(name);
        setDescription(description);
        setIs_active(is_active);
    }

    // Constructor para recuperar datos
    public Categories(int category_id, String name, String description, int is_active, String created_at, String updated_at) {
        setCategory_id(category_id);
        setName(name);
        setDescription(description);
        setIs_active(is_active);
        setCreated_at(created_at);
        setUpdated_at(updated_at);
    }

    public int getCategory_id() { return category_id; }
    public void setCategory_id(int category_id) { this.category_id = category_id; }

    public int getIs_active() { return is_active; }
    public void setIs_active(int is_active) { this.is_active = is_active; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getCreated_at() { return created_at; }
    public void setCreated_at(String created_at) { this.created_at = created_at; }

    public String getUpdated_at() { return updated_at; }
    public void setUpdated_at(String updated_at) { this.updated_at = updated_at; }
}
