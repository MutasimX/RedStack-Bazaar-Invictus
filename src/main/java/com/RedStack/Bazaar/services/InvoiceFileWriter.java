package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.OrderItem;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class InvoiceFileWriter {

    private static final Path INVOICE_FOLDER = Path.of("invoices");

    public Path write(Invoice invoice) {
        Path file = INVOICE_FOLDER.resolve(invoice.getInvoiceNumber() + ".txt");

        try {
            Files.createDirectories(INVOICE_FOLDER);

            try (BufferedWriter writer = Files.newBufferedWriter(file)) {
                writer.write("RedStack Bazaar - Invoice");
                writer.newLine();
                writer.write("Invoice number: " + invoice.getInvoiceNumber());
                writer.newLine();
                writer.write("Issued at: " + invoice.getIssuedAt());
                writer.newLine();
                writer.write("Customer: " + invoice.getOrder().getCustomer().getEmail());
                writer.newLine();
                writer.newLine();

                for (OrderItem item : invoice.getOrder().getItems()) {
                    writer.write(String.format("%s x%d @ %s = %s",
                            item.getProduct().getName(),
                            item.getQuantity(),
                            item.getUnitPrice(),
                            item.lineTotal()));
                    writer.newLine();
                }

                writer.newLine();
                writer.write("Subtotal: " + invoice.getSubtotal() + " OMR");
                writer.newLine();
                writer.write("Fees:     " + invoice.getFees() + " OMR");
                writer.newLine();
                writer.write("VAT 5%:   " + invoice.getVat() + " OMR");
                writer.newLine();
                writer.write("Total:    " + invoice.getTotal() + " OMR");
                writer.newLine();
            }
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not write invoice file " + file, exception);
        }

        return file;
    }
}