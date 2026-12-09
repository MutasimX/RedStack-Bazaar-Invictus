package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.OrderItemRequest;
import com.RedStack.Bazaar.dto.OrderItemResponse;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.CustomerOrder;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.CustomerOrderRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class OrderItemService {

    private final CustomerOrderRepository orders;
    private final ProductRepository products;
    private final AppUserRepository users;

    public OrderItemService(CustomerOrderRepository orders,
                            ProductRepository products,
                            AppUserRepository users) {
        this.orders = orders;
        this.products = products;
        this.users = users;
    }

    // Checkout owns the transaction.
    // Order items cannot be written independently.
    @Transactional(propagation = Propagation.MANDATORY)
    public void addItems(CustomerOrder order,
                         List<OrderItemRequest> requests) {

        if (requests == null || requests.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "At least one order item is required");
        }

        Map<UUID, Long> quantities = new TreeMap<>();

        for (OrderItemRequest request : requests) {
            if (request == null
                    || request.productId() == null
                    || request.quantity() == null
                    || request.quantity() <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Each item needs a productId and a positive quantity");
            }

            quantities.merge(
                    request.productId(),
                    request.quantity().longValue(),
                    Long::sum);
        }

        for (Map.Entry<UUID, Long> entry : quantities.entrySet()) {

            long requested = entry.getValue();

            // Duplicate lines can overflow Integer.MAX_VALUE.
            if (requested > Integer.MAX_VALUE) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Combined product quantity is too large");
            }

            Product product = products
                    .findByIdWithOptimisticLock(entry.getKey())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found: " + entry.getKey()));

            if (requested > product.getStock()) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Insufficient stock for " + product.getName());
            }

            int quantity = (int) requested;

            product.reduceStock(quantity);
            order.addItem(product, quantity);
        }
    }

    @Transactional(readOnly = true)
    public List<OrderItemResponse> getItems(UUID orderId,
                                            String email) {

        AppUser caller = users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Signed-in account not found"));

        CustomerOrder order = orders.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"));

        return visibleItems(order, caller);
    }

    // Called inside an existing transaction.
    List<OrderItemResponse> visibleItems(CustomerOrder order,
                                         AppUser caller) {

        if (caller.getRole() == Roles.ADMIN
                || (caller.getRole() == Roles.CUSTOMER
                && order.getCustomer().getId()
                .equals(caller.getId()))) {

            return order.getItems().stream()
                    .map(OrderItemResponse::fromEntity)
                    .toList();
        }

        if (caller.getRole() == Roles.VENDOR) {

            List<OrderItemResponse> ownLines = order.getItems()
                    .stream()
                    .filter(item -> item.getProduct()
                            .getVendor()
                            .getOwner()
                            .getId()
                            .equals(caller.getId()))
                    .map(OrderItemResponse::fromEntity)
                    .toList();

            if (!ownLines.isEmpty()) {
                return ownLines;
            }
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You cannot view this order");
    }
}