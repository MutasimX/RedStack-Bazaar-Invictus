package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.OrderStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record OrderResponse(
        UUID id,
        OrderStatus status,
        LocalDateTime placedAt,
        List<OrderItemResponse> items,
        UUID invoiceId
) {
}