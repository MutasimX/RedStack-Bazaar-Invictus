package com.RedStack.Bazaar.dto;

import java.math.BigDecimal;
import java.util.UUID;

// Revenue in OMR
public record VendorRevenueResponse(UUID vendorId, String shopName, BigDecimal revenue) {
}
