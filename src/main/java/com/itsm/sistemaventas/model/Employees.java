package com.itsm.sistemaventas.model;

import java.math.BigDecimal;

public class Employees {
    private int employee_id, is_active;
    private String first_name, last_name, position, phone, email, hire_date, updated_at;
    private BigDecimal salary;   // puede ser null

    public Employees() {
        employee_id = 0;
        first_name = "";
        last_name = "";
        position = "";
        phone = "";
        email = "";
        hire_date = "";
        salary = null;
        is_active = 1;
        updated_at = "";
    }

    // Constructor para registrar datos
    public Employees(String first_name, String last_name, String position, String phone, String email,
                     String hire_date, BigDecimal salary, int is_active) {
        setFirst_name(first_name);
        setLast_name(last_name);
        setPosition(position);
        setPhone(phone);
        setEmail(email);
        setHire_date(hire_date);
        setSalary(salary);
        setIs_active(is_active);
    }

    // Constructor para recuperar datos
    public Employees(int employee_id, String first_name, String last_name, String position, String phone,
                     String email, String hire_date, BigDecimal salary, int is_active, String updated_at) {
        setEmployee_id(employee_id);
        setFirst_name(first_name);
        setLast_name(last_name);
        setPosition(position);
        setPhone(phone);
        setEmail(email);
        setHire_date(hire_date);
        setSalary(salary);
        setIs_active(is_active);
        setUpdated_at(updated_at);
    }

    public String getFullName() {
        return first_name + " " + last_name;
    }

    public int getEmployee_id() { return employee_id; }
    public void setEmployee_id(int employee_id) { this.employee_id = employee_id; }

    public int getIs_active() { return is_active; }
    public void setIs_active(int is_active) { this.is_active = is_active; }

    public String getFirst_name() { return first_name; }
    public void setFirst_name(String first_name) { this.first_name = first_name; }

    public String getLast_name() { return last_name; }
    public void setLast_name(String last_name) { this.last_name = last_name; }

    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getHire_date() { return hire_date; }
    public void setHire_date(String hire_date) { this.hire_date = hire_date; }

    public BigDecimal getSalary() { return salary; }
    public void setSalary(BigDecimal salary) { this.salary = salary; }

    public String getUpdated_at() { return updated_at; }
    public void setUpdated_at(String updated_at) { this.updated_at = updated_at; }
}
