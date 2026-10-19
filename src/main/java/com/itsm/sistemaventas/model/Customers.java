package com.itsm.sistemaventas.model;

public class Customers {
    private int customer_id, is_active;
    private String first_name, last_name, email, phone, address, registration_date, updated_at;

    public Customers() {
        customer_id = 0;
        first_name = "";
        last_name = "";
        email = "";
        phone = "";
        address = "";
        registration_date = "";
        is_active = 1;
        updated_at = "";
    }

    // Constructor para registrar datos
    public Customers(String first_name, String last_name, String email, String phone, String address,
                     String registration_date, int is_active) {
        setFirst_name(first_name);
        setLast_name(last_name);
        setEmail(email);
        setPhone(phone);
        setAddress(address);
        setRegistration_date(registration_date);
        setIs_active(is_active);
    }

    // Constructor para recuperar datos
    public Customers(int customer_id, String first_name, String last_name, String email, String phone,
                     String address, String registration_date, int is_active, String updated_at) {
        setCustomer_id(customer_id);
        setFirst_name(first_name);
        setLast_name(last_name);
        setEmail(email);
        setPhone(phone);
        setAddress(address);
        setRegistration_date(registration_date);
        setIs_active(is_active);
        setUpdated_at(updated_at);
    }

    public String getFullName() {
        return first_name + " " + last_name;
    }

    public int getCustomer_id() { return customer_id; }
    public void setCustomer_id(int customer_id) { this.customer_id = customer_id; }

    public int getIs_active() { return is_active; }
    public void setIs_active(int is_active) { this.is_active = is_active; }

    public String getFirst_name() { return first_name; }
    public void setFirst_name(String first_name) { this.first_name = first_name; }

    public String getLast_name() { return last_name; }
    public void setLast_name(String last_name) { this.last_name = last_name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getRegistration_date() { return registration_date; }
    public void setRegistration_date(String registration_date) { this.registration_date = registration_date; }

    public String getUpdated_at() { return updated_at; }
    public void setUpdated_at(String updated_at) { this.updated_at = updated_at; }
}
