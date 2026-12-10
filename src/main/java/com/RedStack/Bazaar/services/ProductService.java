package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.ProductRequest;
import com.RedStack.Bazaar.dto.ProductResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.enums.VendorStatus;
import com.RedStack.Bazaar.exceptions.ExchangeRateUnavailableException;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import com.RedStack.Bazaar.rules.CategoryRule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final Set<String> SORTABLE = Set.of("name", "price", "stock", "category");
    private static final int MAX_PAGE_SIZE = 100;

    static final String BASE_CURRENCY = "OMR";
    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Z]{3}");
    private static final int CONVERTED_SCALE = 2;

    private final ProductRepository productRepository;
    private final Map<Category, CategoryRule> categoryRules;
    private final VendorProfileService vendorProfileService;
    private final VendorProfileRepository vendorProfileRepository;
    private final ExchangeRateClient exchangeRateClient;
    private final ProductDependencyCleaner dependencyCleaner;

    public ProductService(
            ProductRepository productRepository,
            Map<Category, CategoryRule> categoryRules,
            VendorProfileService vendorProfileService,
            VendorProfileRepository vendorProfileRepository,
            ExchangeRateClient exchangeRateClient,
            ProductDependencyCleaner dependencyCleaner
    ) {
        this.productRepository = productRepository;
        this.categoryRules = categoryRules;
        this.vendorProfileService = vendorProfileService;
        this.vendorProfileRepository = vendorProfileRepository;
        this.exchangeRateClient = exchangeRateClient;
        this.dependencyCleaner = dependencyCleaner;
    }


    @Transactional(readOnly = true)
    public Page<ProductResponse> searchProducts(
            Category category,
            String q,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    ) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "minPrice must be <= maxPrice");
        }
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Cannot sort by '" + order.getProperty() + "'. Allowed: " + SORTABLE);
            }
        }
        Pageable safe = PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), MAX_PAGE_SIZE), pageable.getSort());
        String term = (q == null) ? null : q.trim();

        return productRepository.searchCatalog(category, term, minPrice, maxPrice, safe)
                .map(product -> ProductResponse.fromEntity(product, product.getPrice(), BASE_CURRENCY));
    }

    /**
     * F7: price in another currency.
     * Missing/blank/OMR -> stored OMR price, no external call.
     * Malformed code -> 400. Provider failure, timeout, bad data or unknown code -> OMR price + WARN log.
     * The stored product price is never modified.
     */
    @Transactional(readOnly = true)
    public ProductResponse getProductById(UUID id, String currency) {
        Product product = findProductOrThrow(id);
        String target = normalizeCurrency(currency);

        if (target == null || BASE_CURRENCY.equals(target)) {
            return ProductResponse.fromEntity(product, product.getPrice(), BASE_CURRENCY);
        }

        try {
            BigDecimal rate = exchangeRateClient.rateFromOmr(target);
            BigDecimal converted = product.getPrice()
                    .multiply(rate)
                    .setScale(CONVERTED_SCALE, RoundingMode.HALF_UP);
            return ProductResponse.fromEntity(product, converted, target);
        } catch (ExchangeRateUnavailableException ex) {
            log.warn("Exchange rate OMR->{} unavailable ({}); returning OMR price for product {}",
                    target, ex.getMessage(), id);
            return ProductResponse.fromEntity(product, product.getPrice(), BASE_CURRENCY);
        }
    }


    @Transactional
    public ProductResponse createProduct(ProductRequest request, AppUser actor, UUID vendorId) {
        VendorProfile shop;
        if (actor.getRole() == Roles.ADMIN) {
            shop = resolveShopForAdmin(vendorId);
        } else if (actor.getRole() == Roles.VENDOR) {
            shop = vendorProfileService.requireApprovedVendor(actor.getId());
        } else {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to create products");
        }
        return createProduct(request, shop);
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
        return ProductResponse.fromEntity(saved, saved.getPrice(), BASE_CURRENCY);
    }

    @Transactional
    public ProductResponse updateProduct(UUID id, ProductRequest request, AppUser actor) {
        Product product = findProductOrThrow(id);
        authorizeWrite(product, actor);

        applyRequest(product, request);   // vendor is never changed on update
        validateCategoryRules(product);

        Product saved = productRepository.save(product);
        return ProductResponse.fromEntity(saved, saved.getPrice(), BASE_CURRENCY);
    }

    @Transactional
    public void deleteProduct(UUID id, AppUser actor) {
        Product product = findProductOrThrow(id);
        authorizeWrite(product, actor);
        // Remove scans and order lines that point at the product first,
        // otherwise the database refuses the delete (foreign keys)
        dependencyCleaner.removeDependents(product);
        productRepository.delete(product);
    }

    private static String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return null;
        }
        String code = currency.trim().toUpperCase(Locale.ROOT);
        if (!CURRENCY_CODE.matcher(code).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "currency must be a 3-letter code such as USD");
        }
        return code;
    }

    private VendorProfile resolveShopForAdmin(UUID vendorId) {
        if (vendorId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "vendorId query parameter is required when an admin creates a product");
        }
        VendorProfile shop = vendorProfileRepository.findById(vendorId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Vendor not found: " + vendorId));
        if (shop.getStatus() != VendorStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor is not approved");
        }
        return shop;
    }

    private void authorizeWrite(Product product, AppUser actor) {
        if (actor.getRole() == Roles.ADMIN) {
            return;
        }
        if (actor.getRole() != Roles.VENDOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to modify products");
        }
        vendorProfileService.requireApprovedVendor(actor.getId());   // 403 if pending/blocked
        assertOwner(product, actor.getId());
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