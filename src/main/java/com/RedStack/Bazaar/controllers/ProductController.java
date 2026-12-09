package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.ProductRequest;
import com.RedStack.Bazaar.dto.ProductResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.services.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final AppUserRepository appUserRepository;

    public ProductController(ProductService productService, AppUserRepository appUserRepository) {
        this.productService = productService;
        this.appUserRepository = appUserRepository;
    }

    // ---- public reads ----

    @GetMapping
    public ResponseEntity<Page<ProductResponse>> list(
            @RequestParam(required = false) Category category,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return ResponseEntity.ok(
                productService.searchProducts(category, q, minPrice, maxPrice, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> get(@PathVariable UUID id,
                                               @RequestParam(required = false) String currency) {
        return ResponseEntity.ok(productService.getProductById(id, currency));
    }

    // ---- writes: VENDOR (own, approved) and ADMIN ----

    @PostMapping
    @PreAuthorize("hasAnyRole('VENDOR','ADMIN')")
    @Operation(summary = "Create a product",
            description = "VENDOR: created under the caller's own approved shop; vendorId is ignored. "
                    + "ADMIN: vendorId (id of an existing APPROVED shop) is required.")
    public ResponseEntity<ProductResponse> create(
            @Valid @RequestBody ProductRequest request,
            @Parameter(description = "ADMIN only: id of the shop that will own the product")
            @RequestParam(required = false) UUID vendorId,
            Authentication authentication) {
        ProductResponse created =
                productService.createProduct(request, currentUser(authentication), vendorId);
        return ResponseEntity.created(URI.create("/api/products/" + created.getId())).body(created);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('VENDOR','ADMIN')")
    public ResponseEntity<ProductResponse> update(@PathVariable UUID id,
                                                  @Valid @RequestBody ProductRequest request,
                                                  Authentication authentication) {
        return ResponseEntity.ok(
                productService.updateProduct(id, request, currentUser(authentication)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('VENDOR','ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable UUID id, Authentication authentication) {
        productService.deleteProduct(id, currentUser(authentication));
        return ResponseEntity.noContent().build();
    }

    private AppUser currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required");
        }
        String email = authentication.getName().strip().toLowerCase(Locale.ROOT);
        return (AppUser) appUserRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown user"));
    }
}