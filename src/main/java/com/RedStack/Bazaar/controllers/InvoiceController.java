package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.InvoiceResponse;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.services.InvoiceService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@RestController
@RequestMapping("/api/orders/{orderId}/invoice")
public class InvoiceController {

    private final InvoiceService invoiceService;

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<InvoiceResponse> getInvoice(@PathVariable UUID orderId,
                                                      Authentication authentication) {
        InvoiceResponse invoice = invoiceService.getForOrder(
                orderId, authentication.getName(), isAdmin(authentication));
        return ResponseEntity.ok(invoice);
    }

    @GetMapping("/download")
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    public ResponseEntity<Resource> downloadInvoice(@PathVariable UUID orderId,
                                                    Authentication authentication) {
        Invoice invoice = invoiceService.findForOrder(
                orderId, authentication.getName(), isAdmin(authentication));

        FileSystemResource file = new FileSystemResource(invoice.getFilePath());
        if (!file.exists()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice file not found");
        }

        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_PLAIN)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + invoice.getInvoiceNumber() + ".txt\"")
                .body(file);
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }
}