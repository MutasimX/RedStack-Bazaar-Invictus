package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.ProductRequest;
import com.RedStack.Bazaar.dto.ProductResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.enums.VendorStatus;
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
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final Set<String> SORTABLE = Set.of("name", "price", "stock", "category");
    private static final int MAX_PAGE_SIZE = 100;

    private final ProductRepository productRepository;
    private final Map<Category, CategoryRule> categoryRules;
    private final VendorProfileService vendorProfileService;
    private final VendorProfileRepository vendorProfileRepository;

    public ProductService(
            ProductRepository productRepository,
            Map<Category, CategoryRule> categoryRules,
            VendorProfileService vendorProfileService,
            VendorProfileRepository vendorProfileRepository
    ) {
        this.productRepository = productRepository;
        this.categoryRules = categoryRules;
        this.vendorProfileService = vendorProfileService;
        this.vendorProfileRepository = vendorProfileRepository;
    }

    // ---------- public reads ----------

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

    // ---------- writes (VENDOR own / ADMIN any) ----------

    /**
     * VENDOR: always creates under the caller's own approved shop; vendorId is ignored.
     * ADMIN: vendorId (query parameter) selects an existing approved shop and is required.
     */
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
        return ProductResponse.fromEntity(saved, saved.getPrice(), "OMR");
    }

    @Transactional
    public ProductResponse updateProduct(UUID id, ProductRequest request, AppUser actor) {
        Product product = findProductOrThrow(id);
        authorizeWrite(product, actor);

        applyRequest(product, request);   // vendor is never changed on update
        validateCategoryRules(product);

        Product saved = productRepository.save(product);
        return ProductResponse.fromEntity(saved, saved.getPrice(), "OMR");
    }

    @Transactional
    public void deleteProduct(UUID id, AppUser actor) {
        Product product = findProductOrThrow(id);
        authorizeWrite(product, actor);
        productRepository.delete(product);
    }

    // ---------- helpers ----------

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