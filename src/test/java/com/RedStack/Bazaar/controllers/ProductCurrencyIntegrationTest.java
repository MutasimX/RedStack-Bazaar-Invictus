package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.exceptions.ExchangeRateUnavailableException;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import com.RedStack.Bazaar.services.ExchangeRateClient;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:bazaar_currency_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "springdoc.api-docs.path=/v3/api-docs",
        "springdoc.swagger-ui.path=/docs",
        "app.admin.email=currency-test-admin@example.test",
        "app.admin.password=currency-test-only",
        "app.demo.enabled=false"
})
class ProductCurrencyIntegrationTest {

    @LocalServerPort int port;
    @Autowired AppUserRepository users;
    @Autowired VendorProfileRepository vendors;
    @Autowired ProductRepository products;

    @MockitoBean ExchangeRateClient rates;

    private final HttpClient http = HttpClient.newHttpClient();
    private Product product;

    @BeforeEach
    void data() {
        AppUser owner = users.saveAndFlush(
                new AppUser(UUID.randomUUID() + "@example.test", "test-fixture", Roles.VENDOR, true));
        VendorProfile shop = vendors.saveAndFlush(new VendorProfile("Currency Shop", owner));
        Product p = new Product();
        p.setName("Blocks");
        p.setPrice(new BigDecimal("10.000"));
        p.setStock(5);
        p.setCategory(Category.TOYS);
        p.setMinAge(3);
        p.setVendor(shop);
        product = products.saveAndFlush(p);
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static double price(HttpResponse<String> r) {
        return ((Number) JsonPath.read(r.body(), "$.price")).doubleValue();
    }

    @Test
    void publicRequest_convertsWithoutLogin_thenOmrStillOriginal() throws Exception {
        when(rates.rateFromOmr("USD")).thenReturn(new BigDecimal("2.5"));

        var usd = get("/api/products/" + product.getId() + "?currency=usd");
        assertEquals(200, usd.statusCode());
        assertEquals("USD", JsonPath.read(usd.body(), "$.currency"));
        assertEquals(25.0, price(usd), 0.0001);

        var omr = get("/api/products/" + product.getId() + "?currency=OMR");
        assertEquals(200, omr.statusCode());
        assertEquals("OMR", JsonPath.read(omr.body(), "$.currency"));
        assertEquals(10.0, price(omr), 0.0001);
    }

    @Test
    void providerDown_returnsOmrFallback() throws Exception {
        when(rates.rateFromOmr("EUR")).thenThrow(new ExchangeRateUnavailableException("timeout"));

        var r = get("/api/products/" + product.getId() + "?currency=EUR");

        assertEquals(200, r.statusCode());
        assertEquals("OMR", JsonPath.read(r.body(), "$.currency"));
        assertEquals(10.0, price(r), 0.0001);
    }

    @Test
    void missingProduct_returns404() throws Exception {
        var r = get("/api/products/" + UUID.randomUUID() + "?currency=USD");

        assertEquals(404, r.statusCode());
        verifyNoInteractions(rates);
    }

    @Test
    void malformedCurrency_returns400() throws Exception {
        var r = get("/api/products/" + product.getId() + "?currency=US1");

        assertEquals(400, r.statusCode());
        verifyNoInteractions(rates);
    }
}