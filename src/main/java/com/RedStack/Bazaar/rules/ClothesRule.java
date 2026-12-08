package com.RedStack.Bazaar.rules;

import com.RedStack.Bazaar.models.Product;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@Component
public class ClothesRule extends BaseCategoryRule {

    private static final Set<String> VALID_SIZES = Set.of("XS", "S", "M", "L", "XL", "XXL");

    @Override
    public void validate(Product product) {
        requirePositivePrice(product);
        String size = product.getSize();
        if (size == null || !VALID_SIZES.contains(size.trim().toUpperCase())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Clothes size must be one of XS, S, M, L, XL, XXL");
        }
    }
}