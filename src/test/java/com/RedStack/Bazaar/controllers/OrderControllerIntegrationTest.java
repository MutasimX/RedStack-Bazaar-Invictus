
package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.CustomerOrderRepository;
import com.RedStack.Bazaar.repositories.InvoiceRepository;
import com.RedStack.Bazaar.repositories.OrderItemRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import com.RedStack.Bazaar.services.InvoiceFileWriter;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:bazaar_order_api_tests;DB_CLOSE_DELAY=-1",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.show-sql=false",
                "springdoc.api-docs.path=/v3/api-docs",
                "springdoc.swagger-ui.path=/docs",
                "app.admin.email=order-api-admin@example.test",
                "app.admin.password=test-only-password"
        })
class OrderControllerIntegrationTest {

    @Autowired
    private Environment environment;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private VendorProfileRepository vendors;

    @Autowired
    private ProductRepository products;

    @Autowired
    private CustomerOrderRepository orders;

    @Autowired
    private OrderItemRepository orderItems;

    @Autowired
    private InvoiceRepository invoices;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private InvoiceFileWriter fileWriter;

    private OrderApiTestSupport api;

    private AppUser customer;
    private AppUser otherCustomer;
    private AppUser vendorOne;
    private AppUser vendorTwo;
    private AppUser staff;
    private AppUser admin;

    private Product firstProduct;
    private Product secondProduct;

    @BeforeEach
    void setUp() {
        int port = Integer.parseInt(
                environment.getRequiredProperty("local.server.port"));

        api = new OrderApiTestSupport(
                port, users, vendors, products, passwordEncoder);

        customer = api.createUser(Roles.CUSTOMER);
        otherCustomer = api.createUser(Roles.CUSTOMER);
        vendorOne = api.createUser(Roles.VENDOR);
        vendorTwo = api.createUser(Roles.VENDOR);
        staff = api.createUser(Roles.STAFF);
        admin = api.createUser(Roles.ADMIN);

        firstProduct = api.createProduct(
                vendorOne, "Blocks", "2.500", 10);

        secondProduct = api.createProduct(
                vendorTwo, "Puzzle", "4.000", 8);

        when(fileWriter.write(any(Invoice.class)))
                .thenReturn(Path.of("test-invoice.txt"));
    }

    @Test
    void checkout_customerAndAdmin_returnsCreatedWithInvoice()
            throws Exception {

        String request = api.twoProductOrderJson(
                firstProduct, 2, secondProduct, 1);

        HttpResponse<String> customerResponse = api.send(
                "POST", "/api/orders", customer, request);

        assertEquals(201, customerResponse.statusCode());
        assertEquals("PLACED", statusField(customerResponse.body()));

        UUID orderId = OrderApiTestSupport.uuidField(
                customerResponse.body(), "id");

        UUID invoiceId = OrderApiTestSupport.uuidField(
                customerResponse.body(), "invoiceId");

        assertTrue(orders.existsById(orderId));
        assertTrue(invoices.existsById(invoiceId));

        assertEquals(8, stock(firstProduct));
        assertEquals(7, stock(secondProduct));

        assertEquals(
                2,
                OrderApiTestSupport.countOccurrences(
                        customerResponse.body(), "\"productId\""));

        HttpResponse<String> adminResponse = api.send(
                "POST",
                "/api/orders",
                admin,
                api.orderJson(firstProduct, 1));

        assertEquals(201, adminResponse.statusCode());
        assertNotNull(OrderApiTestSupport.uuidField(
                adminResponse.body(), "invoiceId"));

        assertEquals(7, stock(firstProduct));
    }

    @Test
    void checkout_duplicateProducts_aggregatesQuantities()
            throws Exception {

        String request = """
                {
                  "items": [
                    {"productId": "%s", "quantity": 1},
                    {"productId": "%s", "quantity": 2}
                  ]
                }
                """.formatted(
                firstProduct.getId(),
                firstProduct.getId());

        HttpResponse<String> response = api.send(
                "POST", "/api/orders", customer, request);

        assertEquals(201, response.statusCode());

        assertEquals(
                1,
                OrderApiTestSupport.countOccurrences(
                        response.body(), "\"productId\""));

        assertTrue(response.body().contains("\"quantity\":3"));
        assertEquals(7, stock(firstProduct));
    }

    @Test
    void checkout_invalidRequests_returnExpectedStatus()
            throws Exception {

        assertEquals(400, api.send(
                "POST",
                "/api/orders",
                customer,
                "{\"items\":[]}"
        ).statusCode());

        assertEquals(400, api.send(
                "POST",
                "/api/orders",
                customer,
                api.orderJson(firstProduct, 0)
        ).statusCode());

        assertEquals(400, api.send(
                "POST",
                "/api/orders",
                customer,
                api.orderJson(firstProduct, -1)
        ).statusCode());

        assertEquals(404, api.send(
                "POST",
                "/api/orders",
                customer,
                """
                {"items":[{"productId":"%s","quantity":1}]}
                """.formatted(UUID.randomUUID())
        ).statusCode());

        assertEquals(409, api.send(
                "POST",
                "/api/orders",
                customer,
                api.orderJson(firstProduct, 100)
        ).statusCode());

        assertEquals(10, stock(firstProduct));
    }

    @Test
    void checkout_anonymousAndVendor_cannotPlaceOrders()
            throws Exception {

        String request = api.orderJson(firstProduct, 1);

        assertEquals(401, api.send(
                "POST", "/api/orders", null, request
        ).statusCode());

        assertEquals(403, api.send(
                "POST", "/api/orders", vendorOne, request
        ).statusCode());

        assertEquals(403, api.send(
                "POST", "/api/orders", staff, request
        ).statusCode());

        assertEquals(10, stock(firstProduct));
    }

    @Test
    void orderAccess_customerOwnershipAndAdminAccess()
            throws Exception {

        UUID orderId = checkout(customer);

        String path = "/api/orders/" + orderId;

        assertEquals(200, api.send(
                "GET", path, customer, null
        ).statusCode());

        assertEquals(403, api.send(
                "GET", path, otherCustomer, null
        ).statusCode());

        assertEquals(200, api.send(
                "GET", path, admin, null
        ).statusCode());

        assertEquals(403, api.send(
                "GET", path, staff, null
        ).statusCode());

        assertEquals(401, api.send(
                "GET", path, null, null
        ).statusCode());

        assertEquals(404, api.send(
                "GET",
                "/api/orders/" + UUID.randomUUID(),
                admin,
                null
        ).statusCode());
    }

    @Test
    void orderList_returnsOnlyVisibleOrders()
            throws Exception {

        UUID orderId = checkout(customer);

        String id = orderId.toString();

        HttpResponse<String> ownOrders = api.send(
                "GET", "/api/orders", customer, null);

        assertEquals(200, ownOrders.statusCode());
        assertTrue(ownOrders.body().contains(id));

        HttpResponse<String> foreignOrders = api.send(
                "GET", "/api/orders", otherCustomer, null);

        assertEquals(200, foreignOrders.statusCode());
        assertFalse(foreignOrders.body().contains(id));

        HttpResponse<String> vendorOrders = api.send(
                "GET", "/api/orders", vendorOne, null);

        assertEquals(200, vendorOrders.statusCode());
        assertTrue(vendorOrders.body().contains(id));

        HttpResponse<String> adminOrders = api.send(
                "GET", "/api/orders", admin, null);

        assertEquals(200, adminOrders.statusCode());
        assertTrue(adminOrders.body().contains(id));
    }

    @Test
    void orderItems_vendorSeesOnlyOwnedLines()
            throws Exception {

        UUID orderId = checkout(customer);

        String path = "/api/orders/" + orderId + "/items";

        HttpResponse<String> customerResponse = api.send(
                "GET", path, customer, null);

        assertEquals(200, customerResponse.statusCode());
        assertEquals(2, countProducts(customerResponse.body()));

        HttpResponse<String> vendorOneResponse = api.send(
                "GET", path, vendorOne, null);

        assertEquals(200, vendorOneResponse.statusCode());
        assertEquals(1, countProducts(vendorOneResponse.body()));
        assertTrue(vendorOneResponse.body().contains(
                firstProduct.getId().toString()));

        assertFalse(vendorOneResponse.body().contains(
                secondProduct.getId().toString()));

        HttpResponse<String> vendorTwoResponse = api.send(
                "GET", path, vendorTwo, null);

        assertEquals(200, vendorTwoResponse.statusCode());
        assertEquals(1, countProducts(vendorTwoResponse.body()));

        assertEquals(403, api.send(
                "GET", path, otherCustomer, null
        ).statusCode());

        assertEquals(403, api.send(
                "GET", path, staff, null
        ).statusCode());

        assertEquals(401, api.send(
                "GET", path, null, null
        ).statusCode());

        HttpResponse<String> adminResponse = api.send(
                "GET", path, admin, null);

        assertEquals(200, adminResponse.statusCode());
        assertEquals(2, countProducts(adminResponse.body()));
    }

    @Test
    void vendorOrderView_hidesInvoiceAndOtherVendorProducts()
            throws Exception {

        UUID orderId = checkout(customer);

        HttpResponse<String> response = api.send(
                "GET",
                "/api/orders/" + orderId,
                vendorOne,
                null);

        assertEquals(200, response.statusCode());
        assertEquals(1, countProducts(response.body()));

        assertTrue(response.body().contains(
                firstProduct.getId().toString()));

        assertFalse(response.body().contains(
                secondProduct.getId().toString()));

        UUID actualInvoiceId = invoices
                .findByOrder_Id(orderId)
                .orElseThrow()
                .getId();

        assertFalse(response.body().contains(
                actualInvoiceId.toString()));
    }

    @Test
    void status_staffAndAdminCanAdvanceOrder()
            throws Exception {

        UUID orderId = checkout(customer);
        String path = "/api/orders/" + orderId + "/status";

        assertEquals(403, api.send(
                "PATCH", path, customer, statusJson("PAID")
        ).statusCode());

        assertEquals(403, api.send(
                "PATCH", path, vendorOne, statusJson("PAID")
        ).statusCode());

        assertEquals(401, api.send(
                "PATCH", path, null, statusJson("PAID")
        ).statusCode());

        assertEquals(200, api.send(
                "PATCH", path, staff, statusJson("PAID")
        ).statusCode());

        assertEquals(200, api.send(
                "PATCH", path, admin, statusJson("SHIPPED")
        ).statusCode());

        HttpResponse<String> delivered = api.send(
                "PATCH", path, staff, statusJson("DELIVERED"));

        assertEquals(200, delivered.statusCode());
        assertEquals("DELIVERED", statusField(delivered.body()));

        assertEquals(8, stock(firstProduct));

        assertEquals(400, api.send(
                "PATCH", path, admin, statusJson("CANCELLED")
        ).statusCode());

        assertEquals(8, stock(firstProduct));
    }

    @Test
    void cancellation_restoresStockOnlyOnce()
            throws Exception {

        UUID orderId = checkout(customer);
        String path = "/api/orders/" + orderId + "/status";

        assertEquals(8, stock(firstProduct));

        HttpResponse<String> cancelled = api.send(
                "PATCH", path, staff, statusJson("CANCELLED"));

        assertEquals(200, cancelled.statusCode());
        assertEquals("CANCELLED", statusField(cancelled.body()));
        assertEquals(10, stock(firstProduct));

        assertEquals(400, api.send(
                "PATCH", path, staff, statusJson("CANCELLED")
        ).statusCode());

        assertEquals(10, stock(firstProduct));
    }

    @Test
    void checkout_invoiceFailure_rollsBackAfterDatabaseFlush()
            throws Exception {

        long ordersBefore = orders.count();
        long itemsBefore = orderItems.count();
        long invoicesBefore = invoices.count();

        when(fileWriter.write(any(Invoice.class))).thenAnswer(
                invocation -> {
                    entityManager.flush();
                    throw new IllegalStateException(
                            "Forced invoice failure");
                });

        HttpResponse<String> response = api.send(
                "POST",
                "/api/orders",
                customer,
                api.orderJson(firstProduct, 2));

        assertEquals(500, response.statusCode());

        assertEquals(ordersBefore, orders.count());
        assertEquals(itemsBefore, orderItems.count());
        assertEquals(invoicesBefore, invoices.count());

        assertEquals(10, stock(firstProduct));
    }

    private UUID checkout(AppUser buyer) throws Exception {
        HttpResponse<String> response = api.send(
                "POST",
                "/api/orders",
                buyer,
                api.twoProductOrderJson(
                        firstProduct, 2, secondProduct, 1));

        assertEquals(201, response.statusCode(), response.body());

        return OrderApiTestSupport.uuidField(
                response.body(), "id");
    }

    private int stock(Product product) {
        return products.findById(product.getId())
                .orElseThrow()
                .getStock();
    }

    private int countProducts(String response) {
        return OrderApiTestSupport.countOccurrences(
                response, "\"productId\"");
    }

    private String statusJson(String status) {
        return "{\"status\":\"" + status + "\"}";
    }

    private String statusField(String body) {
        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile(
                                "\"status\"\\s*:\\s*\"([A-Z]+)\"")
                        .matcher(body);

        assertTrue(matcher.find(), body);

        return matcher.group(1);
    }
}
