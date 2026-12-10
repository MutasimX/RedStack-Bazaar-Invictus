package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.models.CustomerOrder;
import com.RedStack.Bazaar.models.OrderItem;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.repositories.CustomerOrderRepository;
import com.RedStack.Bazaar.repositories.InvoiceRepository;
import com.RedStack.Bazaar.repositories.ScanRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Deletes the rows that reference a product so the product itself can be deleted.
 * <ul>
 *     <li>Stock scans of the product are deleted.</li>
 *     <li>Order lines for the product are removed from their orders.</li>
 *     <li>An order left with no lines is deleted together with its invoice.
 *     Orders that still have other lines keep their invoice as it was issued.</li>
 * </ul>
 */
@Component
public class ProductDependencyCleaner {

    private static final Logger log = LoggerFactory.getLogger(ProductDependencyCleaner.class);

    private final ScanRecordRepository scans;
    private final CustomerOrderRepository orders;
    private final InvoiceRepository invoices;

    public ProductDependencyCleaner(ScanRecordRepository scans,
                                    CustomerOrderRepository orders,
                                    InvoiceRepository invoices) {
        this.scans = scans;
        this.orders = orders;
        this.invoices = invoices;
    }

    @Transactional
    public void removeDependents(Product product) {
        UUID productId = product.getId();

        int removedScans = scans.deleteByProductId(productId);

        int removedLines = 0;
        int removedOrders = 0;
        for (CustomerOrder order : orders.findContainingProduct(productId)) {
            for (OrderItem item : order.getItems()) {
                if (item.getProduct().getId().equals(productId)) {
                    order.removeItem(item);
                    removedLines++;
                }
            }
            if (order.getItems().isEmpty()) {
                invoices.findByOrder_Id(order.getId()).ifPresent(invoices::delete);
                orders.delete(order);
                removedOrders++;
            }
        }
        orders.flush();

        log.info("Deleting product {}: removed {} scan(s), {} order line(s), {} empty order(s)",
                productId, removedScans, removedLines, removedOrders);
    }
}
