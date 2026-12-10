package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.repositories.OrderItemRepository;
import com.RedStack.Bazaar.repositories.ScanRecordRepository;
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
 *     <li>A product with inventory scan history can't be deleted (409), preserving its stock history.</li>
 * </ul>
 */
@Component
public class ProductDependencyCleaner {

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

        if (scans.existsByProduct_Id(productId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This product has inventory scan history and cannot be deleted");
        }
    }
}
