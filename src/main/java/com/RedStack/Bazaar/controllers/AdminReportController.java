package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.CategoryRevenueResponse;
import com.RedStack.Bazaar.dto.LowStockResponse;
import com.RedStack.Bazaar.dto.TopProductResponse;
import com.RedStack.Bazaar.dto.VendorRevenueResponse;
import com.RedStack.Bazaar.services.AdminReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')") // every endpoint: ADMIN only
public class AdminReportController {

    private final AdminReportService reports;

    public AdminReportController(AdminReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/top-products")
    public ResponseEntity<List<TopProductResponse>> topProducts() {
        return ResponseEntity.ok(reports.topProducts());
    }

    @GetMapping("/revenue-by-vendor")
    public ResponseEntity<List<VendorRevenueResponse>> revenueByVendor() {
        return ResponseEntity.ok(reports.revenueByVendor());
    }

    @GetMapping("/revenue-by-category")
    public ResponseEntity<List<CategoryRevenueResponse>> revenueByCategory() {
        return ResponseEntity.ok(reports.revenueByCategory());
    }

    @GetMapping("/low-stock")
    public ResponseEntity<List<LowStockResponse>> lowStock() {
        return ResponseEntity.ok(reports.lowStock());
    }
}
