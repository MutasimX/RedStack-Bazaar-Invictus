package com.RedStack.Bazaar.rules;

import com.RedStack.Bazaar.models.Product;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class ElectronicsRule extends BaseCategoryRule {

    private static final BigDecimal WARRANTY_FEE_RATE = new BigDecimal("0.02");

    @Override
    public void validate(Product product) {
        requirePositivePrice(product);
        Integer warrantyMonths = product.getWarrantyMonths();
        if (warrantyMonths == null || warrantyMonths < 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Electronics require warrantyMonths of at least 1");
        }
    }

    @Override
    public BigDecimal extraFee(BigDecimal baseAmount) {
        if (baseAmount == null) {
            return BigDecimal.ZERO;
        }
        return baseAmount.multiply(WARRANTY_FEE_RATE).setScale(3, RoundingMode.HALF_UP);
    }
}