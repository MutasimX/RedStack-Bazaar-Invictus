package com.RedStack.Bazaar.rules;

import com.RedStack.Bazaar.models.Product;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ToysRule extends BaseCategoryRule {

    @Override
    public void validate(Product product) {
        requirePositivePrice(product);
        Integer minAge = product.getMinAge();
        if (minAge == null || minAge < 0 || minAge > 18) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Toys minAge must be between 0 and 18");
        }
    }
}