package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.ProductRequest;
import com.RedStack.Bazaar.dto.ProductResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.rules.CategoryRule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.UUID;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final Map<Category, CategoryRule> categoryRules;

    public ProductService(
            ProductRepository productRepository,
            Map<Category, CategoryRule> categoryRules
    ) {
        this.productRepository = productRepository;
        this.categoryRules = categoryRules;
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(
            Category category,
            String q,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    ) {
        return productRepository.searchCatalog(category, q, minPrice, maxPrice, pageable)
                .map(product -> ProductResponse.fromEntity(product, product.getPrice(), "OMR"));
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(UUID id, String currency) {
        Product product = findProductOrThrow(id);
        String targetCurrency = (currency == null || currency.isBlank())
                ? "OMR"
                : currency.trim().toUpperCase();

        BigDecimal convertedPrice = convertCurrency(product.getPrice(), targetCurrency);
        String appliedCurrency = convertedPrice != null ? targetCurrency : "OMR";
        BigDecimal finalPrice = convertedPrice != null ? convertedPrice : product.getPrice();

        return ProductResponse.fromEntity(product, finalPrice, appliedCurrency);
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request, VendorProfile vendor) {
        if (vendor == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor profile is required");
        }

        Product product = new Product();
        applyRequest(product, request);
        product.setVendor(vendor);

        validateCategoryRules(product);

        Product saved = productRepository.save(product);
        return ProductResponse.fromEntity(saved, saved.getPrice(), "OMR");
    }

    @Transactional
    public ProductResponse updateProduct(UUID id, ProductRequest request, UUID currentUserId) {
        Product product = findProductOrThrow(id);
        assertOwner(product, currentUserId);

        applyRequest(product, request);
        validateCategoryRules(product);

        Product saved = productRepository.save(product);
        return ProductResponse.fromEntity(saved, saved.getPrice(), "OMR");
    }

    @Transactional
    public void deleteProduct(UUID id, UUID currentUserId) {
        Product product = findProductOrThrow(id);
        assertOwner(product, currentUserId);
        productRepository.delete(product);
    }

    private Product findProductOrThrow(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Product not found: " + id));
    }

    private void assertOwner(Product product, UUID currentUserId) {
        VendorProfile vendor = product.getVendor();
        UUID ownerId = (vendor != null && vendor.getOwner() != null)
                ? vendor.getOwner().getId()
                : null;
        if (currentUserId == null || ownerId == null || !ownerId.equals(currentUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You do not own this product");
        }
    }

    private void validateCategoryRules(Product product) {
        CategoryRule rule = categoryRules.get(product.getCategory());
        if (rule != null) {
            rule.validate(product);
        }
    }

    private BigDecimal convertCurrency(BigDecimal omrAmount, String targetCurrency) {
        if ("OMR".equals(targetCurrency)) {
            return omrAmount;
        }
        try {
            BigDecimal rate = fetchRateFromApi(targetCurrency);
            return omrAmount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
        } catch (Exception ex) {
            log.warn("Exchange rate lookup failed for currency {}; falling back to OMR", targetCurrency, ex);
            return null;
        }
    }

    private BigDecimal fetchRateFromApi(String targetCurrency) {
        // Wire your Unirest client with timeout here (F7)
        throw new UnsupportedOperationException("Unirest exchange-rate client not yet wired");
    }

    private void applyRequest(Product product, ProductRequest request) {
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setStock(request.getStock());
        product.setCategory(request.getCategory());
        product.setSize(request.getSize());
        product.setWarrantyMonths(request.getWarrantyMonths());
        product.setMaterial(request.getMaterial());
        product.setMinAge(request.getMinAge());
    }
}