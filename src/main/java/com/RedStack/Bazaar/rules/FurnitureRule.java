package com.RedStack.Bazaar.rules;

import com.RedStack.Bazaar.models.Product;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Component
public class FurnitureRule extends BaseCategoryRule {

    private static final BigDecimal DELIVERY_FEE_PER_LINE = new BigDecimal("5.000");

    @Override
    public void validate(Product product) {
        requirePositivePrice(product);
        if (product.getMaterial() == null || product.getMaterial().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Furniture requires a material");
        }
    }

    @Override
    public BigDecimal extraFee(BigDecimal baseAmount) {
        return DELIVERY_FEE_PER_LINE;
    }
}