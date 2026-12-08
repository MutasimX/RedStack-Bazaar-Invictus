package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.models.Product;

import java.math.BigDecimal;
import java.util.UUID;

public class ProductResponse {

    private UUID id;
    private String name;
    private String description;
    private BigDecimal price;
    private String currency;
    private int stock;
    private Category category;
    private String size;
    private Integer warrantyMonths;
    private String material;
    private Integer minAge;
    private UUID vendorId;
    private String vendorShopName;

    public ProductResponse() {
    }

    public ProductResponse(
            UUID id,
            String name,
            String description,
            BigDecimal price,
            String currency,
            int stock,
            Category category,
            String size,
            Integer warrantyMonths,
            String material,
            Integer minAge,
            UUID vendorId,
            String vendorShopName
    ) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.price = price;
        this.currency = currency;
        this.stock = stock;
        this.category = category;
        this.size = size;
        this.warrantyMonths = warrantyMonths;
        this.material = material;
        this.minAge = minAge;
        this.vendorId = vendorId;
        this.vendorShopName = vendorShopName;
    }

    public static ProductResponse fromEntity(Product product, BigDecimal displayPrice, String currency) {
        ProductResponse response = new ProductResponse();
        response.setId(product.getId());
        response.setName(product.getName());
        response.setDescription(product.getDescription());
        response.setPrice(displayPrice);
        response.setCurrency(currency);
        response.setStock(product.getStock());
        response.setCategory(product.getCategory());
        response.setSize(product.getSize());
        response.setWarrantyMonths(product.getWarrantyMonths());
        response.setMaterial(product.getMaterial());
        response.setMinAge(product.getMinAge());
        if (product.getVendor() != null) {
            response.setVendorId(product.getVendor().getId());
            response.setVendorShopName(product.getVendor().getShopName());
        }
        return response;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public String getSize() {
        return size;
    }

    public void setSize(String size) {
        this.size = size;
    }

    public Integer getWarrantyMonths() {
        return warrantyMonths;
    }

    public void setWarrantyMonths(Integer warrantyMonths) {
        this.warrantyMonths = warrantyMonths;
    }

    public String getMaterial() {
        return material;
    }

    public void setMaterial(String material) {
        this.material = material;
    }

    public Integer getMinAge() {
        return minAge;
    }

    public void setMinAge(Integer minAge) {
        this.minAge = minAge;
    }

    public UUID getVendorId() {
        return vendorId;
    }

    public void setVendorId(UUID vendorId) {
        this.vendorId = vendorId;
    }

    public String getVendorShopName() {
        return vendorShopName;
    }

    public void setVendorShopName(String vendorShopName) {
        this.vendorShopName = vendorShopName;
    }
}