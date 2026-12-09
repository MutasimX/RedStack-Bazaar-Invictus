package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.CategoryRevenueResponse;
import com.RedStack.Bazaar.dto.LowStockResponse;
import com.RedStack.Bazaar.dto.TopProductResponse;
import com.RedStack.Bazaar.dto.VendorRevenueResponse;
import com.RedStack.Bazaar.enums.OrderStatus;
import com.RedStack.Bazaar.repositories.OrderItemRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Sales = every order except CANCELLED (its stock was returned).
// Revenue = quantity x unitPrice (price when bought), before category fees and VAT.
@Service
public class AdminReportService {

    private static final int TOP_PRODUCTS = 5;
    private static final int LOW_STOCK_LIMIT = 5;

    private final OrderItemRepository orderItems;
    private final ProductRepository products;

    public AdminReportService(OrderItemRepository orderItems, ProductRepository products) {
        this.orderItems = orderItems;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public List<TopProductResponse> topProducts() {
        return orderItems.findTopSellingProducts(OrderStatus.CANCELLED, PageRequest.of(0, TOP_PRODUCTS));
    }

    @Transactional(readOnly = true)
    public List<VendorRevenueResponse> revenueByVendor() {
        return orderItems.findRevenueByVendor(OrderStatus.CANCELLED);
    }

    @Transactional(readOnly = true)
    public List<CategoryRevenueResponse> revenueByCategory() {
        return orderItems.findRevenueByCategory(OrderStatus.CANCELLED);
    }

    // Stock strictly below 5: stock 4 is listed, stock 5 is not
    @Transactional(readOnly = true)
    public List<LowStockResponse> lowStock() {
        return products.findByStockLessThan(LOW_STOCK_LIMIT).stream()
                .map(LowStockResponse::fromEntity)
                .toList();
    }
}
