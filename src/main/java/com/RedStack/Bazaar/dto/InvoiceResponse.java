package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.models.Invoice;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record InvoiceResponse(
        UUID id,
        String invoiceNumber,
        UUID orderId,
        BigDecimal subtotal,
        BigDecimal fees,
        BigDecimal vat,
        BigDecimal total,
        LocalDateTime issuedAt) {

    public static InvoiceResponse fromEntity(Invoice invoice) {
        return new InvoiceResponse(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                invoice.getOrder().getId(),
                invoice.getSubtotal(),
                invoice.getFees(),
                invoice.getVat(),
                invoice.getTotal(),
                invoice.getIssuedAt());
    }
}