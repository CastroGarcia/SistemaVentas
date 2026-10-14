package com.itsm.sistemaventas.model;

import java.math.BigDecimal;

public class Products {
    private int product_id, stock, min_stock, category_id, is_active;
    private String code, name, description, created_at, updated_at;
    private BigDecimal unit_price;
    private String category_name = "";   // solo lectura: viene del JOIN con categories

    public Products() {
        product_id = 0;
        code = "";
        name = "";
        description = "";
        unit_price = BigDecimal.ZERO;
        stock = 0;
        min_stock = 5;
        category_id = 0;
        is_active = 1;
        created_at = "";
        updated_at = "";
    }

    // Constructor para registrar datos
    public Products(String code, String name, String description, BigDecimal unit_price,
                    int stock, int min_stock, int category_id, int is_active) {
        setCode(code);
        setName(name);
        setDescription(description);
        setUnit_price(unit_price);
        setStock(stock);
        setMin_stock(min_stock);
        setCategory_id(category_id);
        setIs_active(is_active);
    }

    // Constructor para recuperar datos
    public Products(int product_id, String code, String name, String description, BigDecimal unit_price,
                    int stock, int min_stock, int category_id, int is_active, String created_at, String updated_at) {
        setProduct_id(product_id);
        setCode(code);
        setName(name);
        setDescription(description);
        setUnit_price(unit_price);
        setStock(stock);
        setMin_stock(min_stock);
        setCategory_id(category_id);
        setIs_active(is_active);
        setCreated_at(created_at);
        setUpdated_at(updated_at);
    }

    public int getProduct_id() { return product_id; }
    public void setProduct_id(int product_id) { this.product_id = product_id; }

    public int getStock() { return stock; }
    public void setStock(int stock) { this.stock = stock; }

    public int getMin_stock() { return min_stock; }
    public void setMin_stock(int min_stock) { this.min_stock = min_stock; }

    public int getCategory_id() { return category_id; }
    public void setCategory_id(int category_id) { this.category_id = category_id; }

    public int getIs_active() { return is_active; }
    public void setIs_active(int is_active) { this.is_active = is_active; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public BigDecimal getUnit_price() { return unit_price; }
    public void setUnit_price(BigDecimal unit_price) { this.unit_price = unit_price; }

    public String getCreated_at() { return created_at; }
    public void setCreated_at(String created_at) { this.created_at = created_at; }

    public String getUpdated_at() { return updated_at; }
    public void setUpdated_at(String updated_at) { this.updated_at = updated_at; }

    public String getCategory_name() { return category_name; }
    public void setCategory_name(String category_name) { this.category_name = category_name; }
}
