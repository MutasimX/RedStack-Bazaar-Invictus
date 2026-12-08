package com.RedStack.Bazaar.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "invoices")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 20)
    private String invoiceNumber;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal fees;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal vat;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal total;

    @Column(name = "file_path")
    private String filePath;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private CustomerOrder order;

    protected Invoice() {
    }

    private Invoice(Builder builder) {
        this.order = Objects.requireNonNull(builder.order, "order is required");
        this.invoiceNumber = Objects.requireNonNull(builder.invoiceNumber, "invoiceNumber is required");
        this.subtotal = Objects.requireNonNull(builder.subtotal, "subtotal is required");
        this.fees = Objects.requireNonNull(builder.fees, "fees is required");
        this.vat = Objects.requireNonNull(builder.vat, "vat is required");
        this.total = Objects.requireNonNull(builder.total, "total is required");
        this.issuedAt = LocalDateTime.now();
    }

    public UUID getId() {
        return id;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public BigDecimal getFees() {
        return fees;
    }

    public BigDecimal getVat() {
        return vat;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    public CustomerOrder getOrder() {
        return order;
    }

    public static class Builder {

        private CustomerOrder order;
        private String invoiceNumber;
        private BigDecimal subtotal;
        private BigDecimal fees;
        private BigDecimal vat;
        private BigDecimal total;

        public Builder order(CustomerOrder order) {
            this.order = order;
            return this;
        }

        public Builder invoiceNumber(String invoiceNumber) {
            this.invoiceNumber = invoiceNumber;
            return this;
        }

        public Builder subtotal(BigDecimal subtotal) {
            this.subtotal = subtotal;
            return this;
        }

        public Builder fees(BigDecimal fees) {
            this.fees = fees;
            return this;
        }

        public Builder vat(BigDecimal vat) {
            this.vat = vat;
            return this;
        }

        public Builder total(BigDecimal total) {
            this.total = total;
            return this;
        }

        public Invoice build() {
            return new Invoice(this);
        }
    }
}