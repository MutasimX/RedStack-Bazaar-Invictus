package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record OrderStatusRequest(
        @NotNull OrderStatus status
) {
}