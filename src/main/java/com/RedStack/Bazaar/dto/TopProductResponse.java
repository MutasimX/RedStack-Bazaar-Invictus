package com.RedStack.Bazaar.dto;

import java.util.UUID;

public record TopProductResponse(UUID productId, String name, Long quantitySold) {
}
