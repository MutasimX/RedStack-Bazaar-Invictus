package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.CustomerOrder;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.Product;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InvoiceFileWriterTest {

    // JUnit creates an empty folder for each test and deletes it afterwards
    @TempDir
    Path tempFolder;

    @Test
    void writesInvoiceDetailsToATextFile() throws IOException {
        // Arrange
        InvoiceFileWriter writer = new InvoiceFileWriter(tempFolder);
        Invoice invoice = sampleInvoice();

        // Act
        Path file = writer.write(invoice);

        // Assert
        assertEquals(tempFolder.resolve("INV-2026-000123.txt"), file);
        String content = Files.readString(file);
        assertTrue(content.contains("Invoice number: INV-2026-000123"));
        assertTrue(content.contains("Customer: customer@redstack.om"));
        assertTrue(content.contains("Oak coffee table x2 @ 50.000 = 100.000"));
        assertTrue(content.contains("Subtotal: 100.000 OMR"));
        assertTrue(content.contains("Fees:     5.000 OMR"));
        assertTrue(content.contains("VAT 5%:   5.250 OMR"));
        assertTrue(content.contains("Total:    110.250 OMR"));
    }

    @Test
    void deleteRemovesTheInvoiceFile() {
        InvoiceFileWriter writer = new InvoiceFileWriter(tempFolder);
        Path file = writer.write(sampleInvoice());

        writer.delete(file);

        assertFalse(Files.exists(file));
    }

    private Invoice sampleInvoice() {
        AppUser customer = new AppUser("customer@redstack.om", "hash", Roles.CUSTOMER, true);
        CustomerOrder order = new CustomerOrder(customer);

        Product table = new Product();
        table.setName("Oak coffee table");
        table.setCategory(Category.FURNITURE);
        table.setPrice(new BigDecimal("50.000"));
        order.addItem(table, 2);

        return new Invoice.Builder()
                .order(order)
                .invoiceNumber("INV-2026-000123")
                .subtotal(new BigDecimal("100.000"))
                .fees(new BigDecimal("5.000"))
                .vat(new BigDecimal("5.250"))
                .total(new BigDecimal("110.250"))
                .build();
    }
}
