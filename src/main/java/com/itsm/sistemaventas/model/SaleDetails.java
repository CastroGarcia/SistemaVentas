package com.itsm.sistemaventas.model;

import java.math.BigDecimal;

public class SaleDetails {
    private int sale_detail_id, sale_id, product_id, quantity;
    private BigDecimal unit_price;
    private String updated_at;
    // Solo lectura: vienen del JOIN con products
    private String product_code = "", product_name = "";

    public SaleDetails() {
        sale_detail_id = 0;
        sale_id = 0;
        product_id = 0;
        quantity = 0;
        unit_price = BigDecimal.ZERO;
        updated_at = "";
    }

    // Constructor para registrar datos
    public SaleDetails(int sale_id, int product_id, int quantity, BigDecimal unit_price) {
        setSale_id(sale_id);
        setProduct_id(product_id);
        setQuantity(quantity);
        setUnit_price(unit_price);
    }

    // Constructor para recuperar datos
    public SaleDetails(int sale_detail_id, int sale_id, int product_id, int quantity, BigDecimal unit_price, String updated_at) {
        setSale_detail_id(sale_detail_id);
        setSale_id(sale_id);
        setProduct_id(product_id);
        setQuantity(quantity);
        setUnit_price(unit_price);
        setUpdated_at(updated_at);
    }

    public BigDecimal getSubtotal() {
        return unit_price.multiply(BigDecimal.valueOf(quantity));
    }

    public int getSale_detail_id() { return sale_detail_id; }
    public void setSale_detail_id(int sale_detail_id) { this.sale_detail_id = sale_detail_id; }

    public int getSale_id() { return sale_id; }
    public void setSale_id(int sale_id) { this.sale_id = sale_id; }

    public int getProduct_id() { return product_id; }
    public void setProduct_id(int product_id) { this.product_id = product_id; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public BigDecimal getUnit_price() { return unit_price; }
    public void setUnit_price(BigDecimal unit_price) { this.unit_price = unit_price; }

    public String getUpdated_at() { return updated_at; }
    public void setUpdated_at(String updated_at) { this.updated_at = updated_at; }

    public String getProduct_code() { return product_code; }
    public void setProduct_code(String product_code) { this.product_code = product_code; }

    public String getProduct_name() { return product_name; }
    public void setProduct_name(String product_name) { this.product_name = product_name; }
}
