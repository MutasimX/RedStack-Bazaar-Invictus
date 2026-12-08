package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.ProductRequest;
import com.RedStack.Bazaar.dto.ProductResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.services.ProductService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<Page<ProductResponse>> getProducts(
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @PageableDefault(size = 10, sort = "name") Pageable pageable
    ) {
        Page<ProductResponse> result = productService.searchProducts(category, q, minPrice, maxPrice, pageable);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProductById(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "OMR") String currency
    ) {
        ProductResponse response = productService.getProductById(id, currency);
        return ResponseEntity.ok(response);
    }

    @PostMapping
    @PreAuthorize("hasRole('VENDOR')")
    public ResponseEntity<ProductResponse> createProduct(
            @Valid @RequestBody ProductRequest request
    ) {
        VendorProfile currentVendor = resolveCurrentVendor();
        ProductResponse created = productService.createProduct(request, currentVendor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('VENDOR')")
    public ResponseEntity<ProductResponse> updateProduct(
            @PathVariable UUID id,
            @Valid @RequestBody ProductRequest request
    ) {
        UUID currentUserId = resolveCurrentUserId();
        ProductResponse updated = productService.updateProduct(id, request, currentUserId);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('VENDOR')")
    public ResponseEntity<Void> deleteProduct(@PathVariable UUID id) {
        UUID currentUserId = resolveCurrentUserId();
        productService.deleteProduct(id, currentUserId);
        return ResponseEntity.noContent().build();
    }

    private VendorProfile resolveCurrentVendor() {
        throw new UnsupportedOperationException("Resolve authenticated VendorProfile from SecurityContext");
    }

    private UUID resolveCurrentUserId() {
        throw new UnsupportedOperationException("Resolve authenticated user UUID from SecurityContext");
    }
}