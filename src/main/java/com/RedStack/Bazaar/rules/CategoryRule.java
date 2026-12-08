package com.RedStack.Bazaar.rules;

import com.RedStack.Bazaar.models.Product;

import java.math.BigDecimal;

public interface CategoryRule {

    void validate(Product product);

    BigDecimal extraFee(BigDecimal baseAmount);
}