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
import com.RedStack.Bazaar.rules.ToysRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ProductServiceTest {

    ProductRepository repo = mock(ProductRepository.class);
    VendorProfileService vendorService = mock(VendorProfileService.class);
    VendorProfileRepository vendorRepo = mock(VendorProfileRepository.class);
    ExchangeRateClient rates = mock(ExchangeRateClient.class);
    ProductService service;

    AppUser owner = user(Roles.VENDOR);
    AppUser otherVendor = user(Roles.VENDOR);
    AppUser admin = user(Roles.ADMIN);
    AppUser customer = user(Roles.CUSTOMER);
    VendorProfile shop = mock(VendorProfile.class);
    UUID shopId = UUID.randomUUID();

    static AppUser user(Roles role) {
        AppUser u = mock(AppUser.class);
        when(u.getId()).thenReturn(UUID.randomUUID());
        when(u.getRole()).thenReturn(role);
        return u;
    }

    @BeforeEach
    void setUp() {
        service = new ProductService(repo,
                Map.<Category, CategoryRule>of(Category.TOYS, new ToysRule()),
                vendorService, vendorRepo, rates, mock(ProductDependencyCleaner.class));
        when(shop.getId()).thenReturn(shopId);
        when(shop.getOwner()).thenReturn(owner);
        when(shop.getShopName()).thenReturn("Shop");
        when(shop.getStatus()).thenReturn(VendorStatus.APPROVED);
        when(vendorService.requireApprovedVendor(owner.getId())).thenReturn(shop);
        when(repo.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));
    }

    ProductRequest toy(int minAge) {
        return new ProductRequest("Blocks", "desc", new BigDecimal("5"), 3,
                Category.TOYS, null, null, null, minAge);
    }

    Product existing() {
        Product p = new Product();
        p.setVendor(shop);
        p.setName("Old");
        p.setCategory(Category.TOYS);
        p.setPrice(BigDecimal.ONE);
        p.setMinAge(3);
        return p;
    }

    static void assertStatus(HttpStatus expected, Runnable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(expected, ex.getStatusCode());
    }


    @Test void vendorCreatesUnderOwnShop() {
        ProductResponse res = service.createProduct(toy(6), owner, UUID.randomUUID()); // vendorId ignored
        assertEquals(shopId, res.getVendorId());
        verify(vendorRepo, never()).findById(any());
    }

    @Test void pendingOrBlockedVendorCannotCreate() {
        when(vendorService.requireApprovedVendor(otherVendor.getId()))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.createProduct(toy(6), otherVendor, null));
        verify(repo, never()).save(any());
    }

    @Test void customerCannotCreate() {
        assertStatus(HttpStatus.FORBIDDEN, () -> service.createProduct(toy(6), customer, null));
    }

    @Test void adminNeedsVendorId() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.createProduct(toy(6), admin, null));
    }

    @Test void adminCreatesForApprovedShop() {
        when(vendorRepo.findById(shopId)).thenReturn(Optional.of(shop));
        assertEquals(shopId, service.createProduct(toy(6), admin, shopId).getVendorId());
    }

    @Test void adminCannotUseUnapprovedOrMissingShop() {
        VendorProfile pending = mock(VendorProfile.class);
        when(pending.getStatus()).thenReturn(VendorStatus.PENDING);
        UUID pendingId = UUID.randomUUID();
        when(vendorRepo.findById(pendingId)).thenReturn(Optional.of(pending));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.createProduct(toy(6), admin, pendingId));

        UUID missing = UUID.randomUUID();
        when(vendorRepo.findById(missing)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.createProduct(toy(6), admin, missing));
        verify(repo, never()).save(any());
    }

    @Test void invalidCategoryFieldRejectedAndNothingSaved() {
        assertThrows(RuntimeException.class, () -> service.createProduct(toy(19), owner, null));
        verify(repo, never()).save(any());
    }


    @Test void ownerAndAdminCanUpdate() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.of(existing()));
        assertEquals("Blocks", service.updateProduct(id, toy(6), owner).getName());
        assertEquals("Blocks", service.updateProduct(id, toy(6), admin).getName());
    }

    @Test void nonOwnerUpdateForbiddenAndNotSaved() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.of(existing()));
        when(vendorService.requireApprovedVendor(otherVendor.getId())).thenReturn(mock(VendorProfile.class));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.updateProduct(id, toy(6), otherVendor));
        verify(repo, never()).save(any());
    }

    @Test void pendingVendorOwnerCannotUpdate() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.of(existing()));
        when(vendorService.requireApprovedVendor(owner.getId()))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.updateProduct(id, toy(6), owner));
        verify(repo, never()).save(any());
    }

    @Test void nonOwnerDeleteForbidden() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.of(existing()));
        when(vendorService.requireApprovedVendor(otherVendor.getId())).thenReturn(mock(VendorProfile.class));
        assertStatus(HttpStatus.FORBIDDEN, () -> service.deleteProduct(id, otherVendor));
        verify(repo, never()).delete(any(Product.class));
    }

    @Test void ownerAndAdminCanDelete() {
        UUID id = UUID.randomUUID();
        Product p = existing();
        when(repo.findById(id)).thenReturn(Optional.of(p));
        service.deleteProduct(id, owner);
        service.deleteProduct(id, admin);
        verify(repo, times(2)).delete(p);
    }

    @Test void missingProductIs404() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.empty());
        assertStatus(HttpStatus.NOT_FOUND, () -> service.deleteProduct(id, admin));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.updateProduct(id, toy(6), admin));
        assertStatus(HttpStatus.NOT_FOUND, () -> service.getProductById(id, null));
    }


    @Test void searchReturnsEmptyPage() {
        when(repo.searchCatalog(any(), any(), any(), any(), any())).thenReturn(Page.empty());
        Page<ProductResponse> page = service.searchProducts(Category.TOYS, "zzz", null, null, PageRequest.of(0, 10));
        assertTrue(page.isEmpty());
    }

    @Test void searchRejectsUnknownSortAndInvertedRange() {
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.searchProducts(null, null, null, null,
                PageRequest.of(0, 10, Sort.by("passwordHash"))));
        assertStatus(HttpStatus.BAD_REQUEST, () -> service.searchProducts(null, null,
                new BigDecimal("10"), new BigDecimal("1"), PageRequest.of(0, 10)));
    }

    @Test void searchCapsPageSizeAndTrimsQuery() {
        when(repo.searchCatalog(any(), any(), any(), any(), any())).thenReturn(Page.empty());
        service.searchProducts(null, "  lego ", null, null, PageRequest.of(2, 500, Sort.by("price")));
        verify(repo).searchCatalog(isNull(), eq("lego"), isNull(), isNull(),
                eq(PageRequest.of(2, 100, Sort.by("price"))));
    }



    private UUID stubProduct(Product p) {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.of(p));
        return id;
    }

    private Product pricedAt(String omr) {
        Product p = existing();
        p.setPrice(new BigDecimal(omr));
        return p;
    }

    @Test void currencyRate2point5Converts10OmrTo25Usd_andLaterOmrRequestIsStill10() {
        Product p = pricedAt("10");
        UUID id = stubProduct(p);
        when(rates.rateFromOmr("USD")).thenReturn(new BigDecimal("2.5"));

        ProductResponse usd = service.getProductById(id, "USD");
        assertEquals(0, new BigDecimal("25").compareTo(usd.getPrice()));
        assertEquals("USD", usd.getCurrency());

        ProductResponse omr = service.getProductById(id, "OMR");
        assertEquals(0, BigDecimal.TEN.compareTo(omr.getPrice()));
        assertEquals("OMR", omr.getCurrency());

        assertEquals(0, BigDecimal.TEN.compareTo(p.getPrice()));   // stored price untouched
        verify(repo, never()).save(any());
    }

    @Test void currencyMixedCaseAndSpacesAreNormalised() {
        UUID id = stubProduct(pricedAt("10"));
        when(rates.rateFromOmr("USD")).thenReturn(new BigDecimal("2.5"));

        ProductResponse r = service.getProductById(id, " uSd ");

        assertEquals("USD", r.getCurrency());
        verify(rates).rateFromOmr("USD");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "OMR", "omr"})
    void currencyBlankOrOmrSkipsExternalCall(String currency) {
        UUID id = stubProduct(pricedAt("10"));

        ProductResponse r = service.getProductById(id, currency);

        assertEquals("OMR", r.getCurrency());
        assertEquals(0, BigDecimal.TEN.compareTo(r.getPrice()));
        verifyNoInteractions(rates);
    }

    @Test void currencyNullSkipsExternalCall() {
        UUID id = stubProduct(pricedAt("10"));

        assertEquals("OMR", service.getProductById(id, null).getCurrency());
        verifyNoInteractions(rates);
    }

    @Test void currencyProviderFailureFallsBackToOmr() {
        UUID id = stubProduct(pricedAt("10"));
        when(rates.rateFromOmr("EUR")).thenThrow(new ExchangeRateUnavailableException("timeout"));

        ProductResponse r = service.getProductById(id, "EUR");

        assertEquals("OMR", r.getCurrency());
        assertEquals(0, BigDecimal.TEN.compareTo(r.getPrice()));
    }

    @Test void currencyUnknownToProviderFallsBackToOmr() {
        UUID id = stubProduct(pricedAt("10"));
        when(rates.rateFromOmr("XYZ")).thenThrow(new ExchangeRateUnavailableException("No rate for XYZ"));

        ProductResponse r = service.getProductById(id, "XYZ");

        assertEquals("OMR", r.getCurrency());
        assertEquals(0, BigDecimal.TEN.compareTo(r.getPrice()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"US", "US1", "DOLLAR", "$$$"})
    void currencyMalformedCodeReturns400(String currency) {
        UUID id = stubProduct(pricedAt("10"));

        assertStatus(HttpStatus.BAD_REQUEST, () -> service.getProductById(id, currency));
        verifyNoInteractions(rates);
    }

    @Test void currencyConvertedPriceRoundsHalfUpToTwoDecimals() {
        UUID id = stubProduct(pricedAt("0.125"));
        when(rates.rateFromOmr("USD")).thenReturn(new BigDecimal("2.6"));   // 0.325 -> 0.33

        assertEquals(new BigDecimal("0.33"), service.getProductById(id, "USD").getPrice());
    }

    @Test void currencyMissingProductReturns404WithoutCallingProvider() {
        UUID id = UUID.randomUUID();
        when(repo.findById(id)).thenReturn(Optional.empty());

        assertStatus(HttpStatus.NOT_FOUND, () -> service.getProductById(id, "USD"));
        verifyNoInteractions(rates);
    }
}