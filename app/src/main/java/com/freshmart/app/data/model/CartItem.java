package com.freshmart.app.data.model;

import androidx.annotation.NonNull;

/**
 * In-memory shopping cart item with live subtotal helper.
 */
public class CartItem {
    private Product product;
    private int quantity;

    public CartItem() {}

    public CartItem(@NonNull Product product, int quantity) {
        this.product = product;
        this.quantity = Math.max(1, quantity);
    }

    public Product getProduct() { return product; }
    public void setProduct(Product product) { this.product = product; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public double getLineTotal() {
        return product != null ? product.getPrice() * quantity : 0.0;
    }
}
