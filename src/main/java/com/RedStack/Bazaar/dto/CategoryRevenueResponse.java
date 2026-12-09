package com.RedStack.Bazaar.dto;

import com.RedStack.Bazaar.enums.Category;

import java.math.BigDecimal;

// Revenue in OMR
public record CategoryRevenueResponse(Category category, BigDecimal revenue) {
}
