package com.RedStack.Bazaar.rules;

import com.RedStack.Bazaar.models.Product;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

public abstract class BaseCategoryRule implements CategoryRule {

    protected void requirePositivePrice(Product product) {
        if (product == null || product.getPrice() == null || product.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Product price must be greater than zero");
        }
    }

    @Override
    public BigDecimal extraFee(BigDecimal baseAmount) {
        return BigDecimal.ZERO;
    }
}