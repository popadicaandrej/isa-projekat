package com.onlykicks.sneaker;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class SizeStock {

    @Column(name = "size", nullable = false)
    private short size;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    protected SizeStock() {
    }

    public SizeStock(int size, int quantity) {
        this.size = (short) size;
        this.quantity = quantity;
    }

    public int getSize() {
        return size;
    }

    public int getQuantity() {
        return quantity;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof SizeStock other && other.size == size && other.quantity == quantity;
    }

    @Override
    public int hashCode() {
        return 31 * size + quantity;
    }
}
