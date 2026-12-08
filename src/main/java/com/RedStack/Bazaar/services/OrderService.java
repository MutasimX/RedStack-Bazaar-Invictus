package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.OrderItemResponse;
import com.RedStack.Bazaar.dto.OrderRequest;
import com.RedStack.Bazaar.dto.OrderResponse;
import com.RedStack.Bazaar.enums.OrderStatus;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.CustomerOrder;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.OrderItem;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.CustomerOrderRepository;
import com.RedStack.Bazaar.repositories.InvoiceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final CustomerOrderRepository orders;
    private final AppUserRepository users;
    private final InvoiceRepository invoices;
    private final OrderItemService orderItems;
    private final InvoiceService invoiceService;

    public OrderService(CustomerOrderRepository orders,
                        AppUserRepository users,
                        InvoiceRepository invoices,
                        OrderItemService orderItems,
                        InvoiceService invoiceService) {
        this.orders = orders;
        this.users = users;
        this.invoices = invoices;
        this.orderItems = orderItems;
        this.invoiceService = invoiceService;
    }

    @Transactional
    public OrderResponse placeOrder(String email, OrderRequest request) {
        AppUser customer = findUser(email);

        CustomerOrder order = new CustomerOrder(customer);
        orderItems.addItems(order, request.items());

        // Cascade saves the order items. Flush also checks the product versions.
        orders.saveAndFlush(order);
        Invoice invoice = invoiceService.createFor(order);

        return response(order, allLines(order), invoice.getId());
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrders(String email) {
        AppUser caller = findUser(email);

        List<CustomerOrder> visibleOrders = switch (caller.getRole()) {
            case ADMIN -> orders.findAllByOrderByPlacedAtDesc();
            case CUSTOMER -> orders.findByCustomer_IdOrderByPlacedAtDesc(caller.getId());
            case VENDOR -> orders.findForVendor(caller.getId());
            default -> throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You cannot list orders");
        };

        return visibleOrders.stream()
                .map(order -> readResponse(order, caller))
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(UUID orderId, String email) {
        AppUser caller = findUser(email);
        CustomerOrder order = orders.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        return readResponse(order, caller);
    }

    @Transactional
    public OrderResponse updateStatus(UUID orderId, OrderStatus nextStatus) {
        CustomerOrder order = orders.findForStatusUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        OrderStatus current = order.getStatus();
        boolean allowed = switch (current) {
            case PLACED -> nextStatus == OrderStatus.PAID
                    || nextStatus == OrderStatus.CANCELLED;
            case PAID -> nextStatus == OrderStatus.SHIPPED
                    || nextStatus == OrderStatus.CANCELLED;
            case SHIPPED -> nextStatus == OrderStatus.DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };

        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot change order status from " + current + " to " + nextStatus);
        }

        if (nextStatus == OrderStatus.CANCELLED) {
            for (OrderItem item : order.getItems()) {
                item.getProduct().increaseStock(item.getQuantity());
            }
        }

        order.setStatus(nextStatus);
        orders.flush();
        return response(order, allLines(order), null);
    }

    private OrderResponse readResponse(CustomerOrder order, AppUser caller) {
        List<OrderItemResponse> lines = orderItems.visibleItems(order, caller);
        UUID invoiceId = null;

        if (caller.getRole() != Roles.VENDOR) {
            invoiceId = invoices.findByOrder_Id(order.getId())
                    .map(Invoice::getId)
                    .orElse(null);
        }

        return response(order, lines, invoiceId);
    }

    private List<OrderItemResponse> allLines(CustomerOrder order) {
        return order.getItems().stream()
                .map(OrderItemResponse::fromEntity)
                .toList();
    }

    private OrderResponse response(CustomerOrder order,
                                   List<OrderItemResponse> lines,
                                   UUID invoiceId) {
        return new OrderResponse(
                order.getId(), order.getStatus(), order.getPlacedAt(), lines, invoiceId);
    }

    private AppUser findUser(String email) {
        return users.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Signed-in account not found"));
    }
}