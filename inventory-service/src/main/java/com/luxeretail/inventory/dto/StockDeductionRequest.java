
package com.luxeretail.inventory.dto;

public class StockDeductionRequest {

    private String sku;
    private Integer quantity;

    public StockDeductionRequest() {
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}
