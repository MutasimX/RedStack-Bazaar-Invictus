package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.dto.OrderItemResponse;
import com.RedStack.Bazaar.services.OrderItemService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders/{orderId}/items")
public class OrderItemController {

    private final OrderItemService items;

    public OrderItemController(OrderItemService items) {
        this.items = items;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('CUSTOMER', 'VENDOR', 'ADMIN')")
    public ResponseEntity<List<OrderItemResponse>> getItems(
            @PathVariable UUID orderId, Principal principal) {
        return ResponseEntity.ok(items.getItems(orderId, principal.getName()));
    }
}