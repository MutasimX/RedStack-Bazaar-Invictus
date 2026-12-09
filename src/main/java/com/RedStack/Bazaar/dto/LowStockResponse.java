package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.models.Product;

import java.util.UUID;

public record LowStockResponse(UUID productId, String name, int stock) {

    public static LowStockResponse fromEntity(Product product) {
        return new LowStockResponse(product.getId(), product.getName(), product.getStock());
    }
}
