package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.InvoiceResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.models.CustomerOrder;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.OrderItem;
import com.RedStack.Bazaar.repositories.InvoiceRepository;
import com.RedStack.Bazaar.rules.CategoryRule;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class InvoiceService {

    private static final Logger log = LoggerFactory.getLogger(InvoiceService.class);

    private static final BigDecimal VAT_RATE = new BigDecimal("0.05");

    // Shared by every request; AtomicLong makes "add 1 and read" one safe step
    private static final AtomicLong INVOICE_COUNTER = new AtomicLong();

    private final InvoiceRepository invoices;
    private final InvoiceFileWriter fileWriter;
    private final Map<Category, CategoryRule> categoryRules;

    public InvoiceService(InvoiceRepository invoices,
                          InvoiceFileWriter fileWriter,
                          Map<Category, CategoryRule> categoryRules) {
        this.invoices = invoices;
        this.fileWriter = fileWriter;
        this.categoryRules = categoryRules;
    }

    // Continue numbering after a restart from the highest number already saved.
    // count() was not safe: a rolled-back checkout leaves a gap (1, 2, 4), so after
    // a restart count() = 3 and the next number (4) would already exist.
    @PostConstruct
    void initCounter() {
        long highest = invoices.findHighestInvoiceNumber()
                .map(InvoiceService::counterPartOf)
                .orElse(0L);
        INVOICE_COUNTER.set(highest);
    }

    // "INV-2026-000004" -> 4
    static long counterPartOf(String invoiceNumber) {
        return Long.parseLong(invoiceNumber.substring(invoiceNumber.lastIndexOf('-') + 1));
    }

    @Transactional
    public Invoice createFor(CustomerOrder order) {
        List<OrderItem> items = order.getItems();
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Cannot create an invoice for an order with no items");
        }

        BigDecimal subtotal = calculateSubtotal(items);
        BigDecimal fees = calculateFees(items);
        BigDecimal vat = calculateVat(subtotal, fees);
        BigDecimal total = subtotal.add(fees).add(vat);

        Invoice invoice = new Invoice.Builder()
                .order(order)
                .invoiceNumber(nextInvoiceNumber())
                .subtotal(subtotal)
                .fees(fees)
                .vat(vat)
                .total(total)
                .build();

        Invoice saved = invoices.save(invoice);
        Path file = fileWriter.write(saved);
        saved.setFilePath(file.toString());
        deleteFileIfTransactionRollsBack(file);

        log.info("Invoice {} created for order {}", saved.getInvoiceNumber(), order.getId());
        return saved;
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(UUID invoiceId, String email, boolean isAdmin) {
        Invoice invoice = findInvoiceForCaller(invoiceId, email, isAdmin);
        return InvoiceResponse.fromEntity(invoice);
    }

    @Transactional(readOnly = true)
    public Path getInvoiceFile(UUID invoiceId, String email, boolean isAdmin) {
        Invoice invoice = findInvoiceForCaller(invoiceId, email, isAdmin);

        if (invoice.getFilePath() == null || !Files.exists(Path.of(invoice.getFilePath()))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice file not found");
        }
        return Path.of(invoice.getFilePath());
    }

    // Customers may only see their own invoices; admins may see every invoice
    private Invoice findInvoiceForCaller(UUID invoiceId, String email, boolean isAdmin) {
        Invoice invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found"));

        String ownerEmail = invoice.getOrder().getCustomer().getEmail();
        if (!isAdmin && !ownerEmail.equalsIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This invoice belongs to another customer");
        }
        return invoice;
    }

    // createFor joins the caller's transaction (e.g. OrderService.placeOrder).
    // If that transaction is rolled back, the database forgets the invoice,
    // so the text file is deleted too.
    private void deleteFileIfTransactionRollsBack(Path file) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return; // no transaction running (e.g. in a plain unit test)
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    fileWriter.delete(file);
                    log.warn("Transaction rolled back, deleted invoice file {}", file);
                }
            }
        });
    }

    BigDecimal calculateSubtotal(List<OrderItem> items) {
        return items.stream()
                .map(OrderItem::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    BigDecimal calculateFees(List<OrderItem> items) {
        return items.stream()
                .map(this::feeFor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    BigDecimal calculateVat(BigDecimal subtotal, BigDecimal fees) {
        return subtotal.add(fees)
                .multiply(VAT_RATE)
                .setScale(3, RoundingMode.HALF_UP);
    }

    String nextInvoiceNumber() {
        int year = LocalDate.now().getYear();
        return String.format("INV-%d-%06d", year, INVOICE_COUNTER.incrementAndGet());
    }

    private BigDecimal feeFor(OrderItem item) {
        CategoryRule rule = categoryRules.get(item.getProduct().getCategory());
        return rule.extraFee(item.lineTotal());
    }
}