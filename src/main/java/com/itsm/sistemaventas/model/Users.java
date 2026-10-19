package com.itsm.sistemaventas.model;

public class Users {
    private int user_id, is_active, employee_id;
    private String username, password, role, created_at, updated_at, last_login;

    public Users() {
        user_id = 0;
        username = "";
        password = "";
        role = "";
        is_active = 0;
        created_at = "";
        updated_at = "";
        last_login = "";
        employee_id = 0;
    }

    // Constructor para registrar datos
    public Users(String username, String password, String role, int is_active, int employee_id) {
        setUsername(username);
        setPassword(password);
        setRole(role);
        setIs_active(is_active);
        setEmployee_id(employee_id);
    }

    // Constructor para recuperar datos
    public Users(int user_id, String username, String password, String role, int is_active, String created_at, String updated_at, String last_login, int employee_id) {
        setUser_id(user_id);
        setUsername(username);
        setPassword(password);
        setRole(role);
        setIs_active(is_active);
        setCreated_at(created_at);
        setUpdated_at(updated_at);
        setLast_login(last_login);
        setEmployee_id(employee_id);
    }

    public int getUser_id() {
        return user_id;
    }

    public void setUser_id(int user_id) {
        this.user_id = user_id;
    }

    public int getIs_active() {
        return is_active;
    }

    public void setIs_active(int is_active) {
        this.is_active = is_active;
    }

    public int getEmployee_id() {
        return employee_id;
    }

    public void setEmployee_id(int employee_id) {
        this.employee_id = employee_id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getCreated_at() {
        return created_at;
    }

    public void setCreated_at(String created_at) {
        this.created_at = created_at;
    }

    public String getUpdated_at() {
        return updated_at;
    }

    public void setUpdated_at(String updated_at) {
        this.updated_at = updated_at;
    }

    public String getLast_login() {
        return last_login;
    }

    public void setLast_login(String last_login) {
        this.last_login = last_login;
    }
}
