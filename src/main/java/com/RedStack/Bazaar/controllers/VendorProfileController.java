package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.VendorProfileRequest;
import com.RedStack.Bazaar.dto.VendorProfileResponse;
import com.RedStack.Bazaar.dto.VendorStatusRequest;
import com.RedStack.Bazaar.services.VendorProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
public class VendorProfileController {

    private final VendorProfileService vendors;

    public VendorProfileController(VendorProfileService vendors) {
        this.vendors = vendors;
    }

    @PostMapping("/api/vendors")
    @PreAuthorize("hasRole('VENDOR')")
    public ResponseEntity<VendorProfileResponse> createShop(
            @Valid @RequestBody VendorProfileRequest request, Principal principal) {
        VendorProfileResponse shop = vendors.createShop(principal.getName(), request.shopName());
        return ResponseEntity.status(HttpStatus.CREATED).body(shop);
    }

    // The signed-in vendor's own shop, so the storefront can list only that vendor's products.
    @GetMapping("/api/vendors/me")
    @PreAuthorize("hasRole('VENDOR')")
    public ResponseEntity<VendorProfileResponse> myShop(Principal principal) {
        return ResponseEntity.ok(vendors.getMyShop(principal.getName()));
    }

    // All shops, including new pending ones, for the admin's approval list
    @GetMapping("/api/admin/vendors")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<VendorProfileResponse>> listShops() {
        return ResponseEntity.ok(vendors.listShops());
    }

    @PatchMapping("/api/admin/vendors/{vendorId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<VendorProfileResponse> updateStatus(
            @PathVariable UUID vendorId, @Valid @RequestBody VendorStatusRequest request) {
        return ResponseEntity.ok(vendors.updateStatus(vendorId, request.status()));
    }
}
