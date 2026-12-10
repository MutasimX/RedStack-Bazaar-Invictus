package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.repositories.OrderItemRepository;
import com.RedStack.Bazaar.repositories.ScanRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

/**
 * Prepares a product for deletion.
 * <ul>
 *     <li>A product that appears in any order can't be deleted (409), so orders,
 *     invoices and reports are never changed after a sale.</li>
 *     <li>Otherwise its stock scans are deleted, so the product itself can be deleted.</li>
 * </ul>
 */
@Component
public class ProductDependencyCleaner {

    private static final Logger log = LoggerFactory.getLogger(ProductDependencyCleaner.class);

    private final ScanRecordRepository scans;
    private final OrderItemRepository orderItems;

    public ProductDependencyCleaner(ScanRecordRepository scans, OrderItemRepository orderItems) {
        this.scans = scans;
        this.orderItems = orderItems;
    }

    @Transactional
    public void removeDependents(Product product) {
        UUID productId = product.getId();

        // A sold product is part of orders and invoices, so it must not be deleted
        if (orderItems.existsByProduct_Id(productId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This product has orders and can't be deleted");
        }

        int removedScans = scans.deleteByProductId(productId);
        log.info("Deleting product {}: removed {} scan(s)", productId, removedScans);
    }
}
