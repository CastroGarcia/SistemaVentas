package com.itsm.sistemaventas.model;

import java.math.BigDecimal;

public class Sales {
    public static final String PENDING = "pending";
    public static final String PAID = "paid";
    public static final String CANCELLED = "cancelled";

    private int sale_id, customer_id, employee_id;
    private String sale_date, status, payment_method, updated_at;
    private BigDecimal total;   // lo calculan los triggers de sale_details
    // Solo lectura: vienen del JOIN con customers y employees
    private String customer_name = "", employee_name = "";

    public Sales() {
        sale_id = 0;
        sale_date = "";
        customer_id = 0;
        employee_id = 0;
        total = BigDecimal.ZERO;
        status = PENDING;
        payment_method = "cash";
        updated_at = "";
    }

    // Constructor para registrar datos (sale_date y total los pone la BD)
    public Sales(int customer_id, int employee_id, String status, String payment_method) {
        setCustomer_id(customer_id);
        setEmployee_id(employee_id);
        setStatus(status);
        setPayment_method(payment_method);
    }

    // Constructor para recuperar datos
    public Sales(int sale_id, String sale_date, int customer_id, int employee_id, BigDecimal total,
                 String status, String payment_method, String updated_at) {
        setSale_id(sale_id);
        setSale_date(sale_date);
        setCustomer_id(customer_id);
        setEmployee_id(employee_id);
        setTotal(total);
        setStatus(status);
        setPayment_method(payment_method);
        setUpdated_at(updated_at);
    }

    /** Etiqueta en español para el valor del ENUM status. */
    public static String statusLabel(String status) {
        if (status == null) return "";
        return switch (status) {
            case PENDING -> "Pendiente";
            case PAID -> "Pagada";
            case CANCELLED -> "Cancelada";
            default -> status;
        };
    }

    /** Etiqueta en español para el valor del ENUM payment_method. */
    public static String paymentLabel(String method) {
        if (method == null) return "";
        return switch (method) {
            case "cash" -> "Efectivo";
            case "card" -> "Tarjeta";
            case "transfer" -> "Transferencia";
            case "other" -> "Otro";
            default -> method;
        };
    }

    public int getSale_id() { return sale_id; }
    public void setSale_id(int sale_id) { this.sale_id = sale_id; }

    public int getCustomer_id() { return customer_id; }
    public void setCustomer_id(int customer_id) { this.customer_id = customer_id; }

    public int getEmployee_id() { return employee_id; }
    public void setEmployee_id(int employee_id) { this.employee_id = employee_id; }

    public String getSale_date() { return sale_date; }
    public void setSale_date(String sale_date) { this.sale_date = sale_date; }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPayment_method() { return payment_method; }
    public void setPayment_method(String payment_method) { this.payment_method = payment_method; }

    public String getUpdated_at() { return updated_at; }
    public void setUpdated_at(String updated_at) { this.updated_at = updated_at; }

    public String getCustomer_name() { return customer_name; }
    public void setCustomer_name(String customer_name) { this.customer_name = customer_name; }

    public String getEmployee_name() { return employee_name; }
    public void setEmployee_name(String employee_name) { this.employee_name = employee_name; }
}
