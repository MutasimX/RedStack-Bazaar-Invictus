
package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.ScanRequest;
import com.RedStack.Bazaar.dto.ScanResponse;
import com.RedStack.Bazaar.dto.ScanHistoryResponse;
import com.RedStack.Bazaar.dto.ScanCorrectionRequest;

import com.RedStack.Bazaar.services.ScanService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory/scans")
public class InventoryScanController {

    private final ScanService scanService;

    public InventoryScanController(ScanService scanService) {
        this.scanService = scanService;
    }

    // Receive a delivery
    @PostMapping
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public ResponseEntity<ScanResponse> receiveDelivery(
            @Valid @RequestBody ScanRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest) {

        String operatorEmail = authentication.getName();
        String sourceIp = httpRequest.getRemoteAddr();

        ScanResponse response = scanService.receiveDelivery(
                request,
                operatorEmail,
                sourceIp
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // Get all scan records
    @GetMapping
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public ResponseEntity<List<ScanHistoryResponse>> getAllScans() {

        return ResponseEntity.ok(scanService.getAllScans());
    }

    // Get one scan record
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('STAFF', 'ADMIN')")
    public ResponseEntity<ScanHistoryResponse> getScanById(
            @PathVariable UUID id) {

        return ResponseEntity.ok(scanService.getScanById(id));
    }

    // Correct a scan record
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ScanHistoryResponse> correctScan(
            @PathVariable UUID id,
            @Valid @RequestBody ScanCorrectionRequest request) {

        return ResponseEntity.ok(scanService.correctScan(id, request));
    }

    // Delete all scan history
    @DeleteMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteAllScans() {

        scanService.deleteAllScans();

        return ResponseEntity.noContent().build();
    }
}
