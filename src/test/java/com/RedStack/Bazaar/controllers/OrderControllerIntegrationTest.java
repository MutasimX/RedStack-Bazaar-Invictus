
package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.enums.VendorStatus;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.CustomerOrderRepository;
import com.RedStack.Bazaar.repositories.InvoiceRepository;
import com.RedStack.Bazaar.repositories.OrderItemRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import com.RedStack.Bazaar.services.InvoiceFileWriter;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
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
                "app.admin.password=Issue95TestPassword!",
                "app.demo.enabled=false"
        }
)
class OrderControllerIntegrationTest {

    private static final String PASSWORD = "Issue95TestPassword!";
    private static final String ORDERS = "/api/orders";

    @LocalServerPort int port;

    @Autowired AppUserRepository users;
    @Autowired VendorProfileRepository vendors;
    @Autowired ProductRepository products;
    @Autowired CustomerOrderRepository orderRows;
    @Autowired OrderItemRepository itemRows;
    @Autowired InvoiceRepository invoiceRows;
    @Autowired PasswordEncoder encoder;
    @Autowired EntityManager entityManager;

    @MockitoBean InvoiceFileWriter fileWriter;

    private final HttpClient client = HttpClient.newHttpClient();

    private AppUser customer;
    private AppUser otherCustomer;
    private AppUser firstVendor;
    private AppUser secondVendor;
    private AppUser unrelatedVendor;
    private AppUser staff;
    private AppUser admin;

    private Product firstProduct;
    private Product secondProduct;

    @BeforeEach
    void prepareData() {
        customer = createUser(Roles.CUSTOMER);
        otherCustomer = createUser(Roles.CUSTOMER);
        firstVendor = createUser(Roles.VENDOR);
        secondVendor = createUser(Roles.VENDOR);
        unrelatedVendor = createUser(Roles.VENDOR);
        staff = createUser(Roles.STAFF);
        admin = createUser(Roles.ADMIN);

        firstProduct = createProduct(
                firstVendor, "Blocks", "2.500", 10);

        secondProduct = createProduct(
                secondVendor, "Puzzle", "4.000", 8);

        when(fileWriter.write(any(Invoice.class)))
                .thenReturn(Path.of("test-invoice.txt"));
    }

    @Test
    void placeOrder_customerCheckout_returnsCreated() throws Exception {
        var response = request(
                "POST", ORDERS, customer,
                orderJson(firstProduct, 2));

        assertStatus(201, response);

        var json = JsonPath.parse(response.body());

        assertEquals("PLACED", json.read("$.status", String.class));
        assertEquals(1, json.read("$.items.length()", Integer.class));
        assertEquals(2, json.read("$.items[0].quantity", Integer.class));

        UUID orderId = UUID.fromString(
                json.read("$.id", String.class));

        UUID invoiceId = UUID.fromString(
                json.read("$.invoiceId", String.class));

        assertTrue(orderRows.existsById(orderId));
        assertTrue(invoiceRows.existsById(invoiceId));
        assertEquals(8, stock(firstProduct));
    }

    @Test
    void placeOrder_adminCheckout_returnsCreated() throws Exception {
        var response = request(
                "POST", ORDERS, admin,
                orderJson(firstProduct, 1));

        assertStatus(201, response);

        var json = JsonPath.parse(response.body());

        assertEquals("PLACED", json.read("$.status", String.class));
        assertNotNull(json.read("$.invoiceId"));
        assertEquals(9, stock(firstProduct));
    }

    @Test
    void placeOrder_duplicateProducts_aggregatesQuantities()
            throws Exception {

        var response = request(
                "POST", ORDERS, customer,
                twoProductOrderJson(
                        firstProduct, 2,
                        firstProduct, 3));

        assertStatus(201, response);

        var json = JsonPath.parse(response.body());

        assertEquals(1, json.read("$.items.length()", Integer.class));
        assertEquals(5, json.read("$.items[0].quantity", Integer.class));
        assertEquals(5, stock(firstProduct));

        Number total = json.read("$.items[0].lineTotal");

        assertEquals(0, new BigDecimal("12.500")
                .compareTo(new BigDecimal(total.toString())));
    }

    @Test
    void placeOrder_multipleVendors_reducesBothStocks()
            throws Exception {

        var response = request(
                "POST", ORDERS, customer,
                twoProductOrderJson(
                        firstProduct, 2,
                        secondProduct, 3));

        assertStatus(201, response);

        var json = JsonPath.parse(response.body());

        assertEquals(2, json.read("$.items.length()", Integer.class));
        assertNotNull(json.read("$.invoiceId"));
        assertEquals(8, stock(firstProduct));
        assertEquals(5, stock(secondProduct));
    }

    @Test
    void placeOrder_invalidRequests_returnBadRequest()
            throws Exception {

        long ordersBefore = orderRows.count();

        assertStatus(400, request(
                "POST", ORDERS, customer,
                "{\"items\":[]}"));

        assertStatus(400, request(
                "POST", ORDERS, customer,
                orderJson(firstProduct, 0)));

        assertStatus(400, request(
                "POST", ORDERS, customer,
                orderJson(firstProduct, -1)));

        assertStatus(400, request(
                "POST", ORDERS, customer,
                "{\"items\":[null]}"));

        assertStatus(400, request(
                "POST", ORDERS, customer,
                "{\"items\":[{\"quantity\":1}]}"));

        assertEquals(10, stock(firstProduct));
        assertEquals(ordersBefore, orderRows.count());
    }

    @Test
    void placeOrder_missingProduct_returnsNotFound()
            throws Exception {

        String body = """
                {
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": 1
                    }
                  ]
                }
                """.formatted(UUID.randomUUID());

        var response = request(
                "POST", ORDERS, customer, body);

        assertStatus(404, response);

        String message = JsonPath.parse(response.body())
                .read("$.message", String.class);

        assertTrue(message.contains("Product not found"));
    }

    @Test
    void placeOrder_insufficientStock_returnsConflict()
            throws Exception {

        long ordersBefore = orderRows.count();
        long itemsBefore = itemRows.count();
        long invoicesBefore = invoiceRows.count();

        var response = request(
                "POST", ORDERS, customer,
                twoProductOrderJson(
                        firstProduct, 6,
                        firstProduct, 5));

        assertStatus(409, response);

        String message = JsonPath.parse(response.body())
                .read("$.message", String.class);

        assertTrue(message.contains("Insufficient stock"));

        assertEquals(10, stock(firstProduct));
        assertEquals(ordersBefore, orderRows.count());
        assertEquals(itemsBefore, itemRows.count());
        assertEquals(invoicesBefore, invoiceRows.count());
    }

    @Test
    void placeOrder_unauthorizedRoles_areRejected()
            throws Exception {

        String body = orderJson(firstProduct, 1);

        assertStatus(401, request(
                "POST", ORDERS, null, body));

        assertStatus(403, request(
                "POST", ORDERS, firstVendor, body));

        assertStatus(403, request(
                "POST", ORDERS, staff, body));

        assertEquals(10, stock(firstProduct));
    }

    @Test
    void getOrder_customerOwnership_isEnforced()
            throws Exception {

        UUID id = placeOrder(
                customer, orderJson(firstProduct, 1));

        String path = ORDERS + "/" + id;

        assertStatus(200, request(
                "GET", path, customer, null));

        assertStatus(200, request(
                "GET", path, admin, null));

        assertStatus(403, request(
                "GET", path, otherCustomer, null));

        assertStatus(403, request(
                "GET", path, unrelatedVendor, null));

        assertStatus(403, request(
                "GET", path, staff, null));

        assertStatus(401, request(
                "GET", path, null, null));

        assertStatus(404, request(
                "GET", ORDERS + "/" + UUID.randomUUID(),
                customer, null));
    }

    @Test
    void getOrders_returnsOnlyVisibleOrders()
            throws Exception {

        UUID firstOrder = placeOrder(
                customer, orderJson(firstProduct, 1));

        UUID secondOrder = placeOrder(
                otherCustomer, orderJson(secondProduct, 1));

        List<String> customerOrders = orderIds(customer);

        assertTrue(customerOrders.contains(firstOrder.toString()));
        assertFalse(customerOrders.contains(secondOrder.toString()));

        List<String> otherOrders = orderIds(otherCustomer);

        assertTrue(otherOrders.contains(secondOrder.toString()));
        assertFalse(otherOrders.contains(firstOrder.toString()));

        List<String> vendorOrders = orderIds(firstVendor);

        assertTrue(vendorOrders.contains(firstOrder.toString()));
        assertFalse(vendorOrders.contains(secondOrder.toString()));

        List<String> adminOrders = orderIds(admin);

        assertTrue(adminOrders.contains(firstOrder.toString()));
        assertTrue(adminOrders.contains(secondOrder.toString()));

        assertStatus(401, request(
                "GET", ORDERS, null, null));

        assertStatus(403, request(
                "GET", ORDERS, staff, null));
    }

    @Test
    void getOrder_vendorSeesOnlyOwnLinesAndNoInvoice()
            throws Exception {

        UUID id = placeOrder(
                customer,
                twoProductOrderJson(
                        firstProduct, 1,
                        secondProduct, 1));

        String path = ORDERS + "/" + id;

        var vendorResponse = request(
                "GET", path, firstVendor, null);

        assertStatus(200, vendorResponse);

        var vendorJson = JsonPath.parse(vendorResponse.body());

        assertEquals(1,
                vendorJson.read("$.items.length()", Integer.class));

        assertEquals(firstProduct.getId().toString(),
                vendorJson.read("$.items[0].productId", String.class));

        assertNull(vendorJson.read("$.invoiceId"));

        var secondResponse = request(
                "GET", path, secondVendor, null);

        assertStatus(200, secondResponse);

        var secondJson = JsonPath.parse(secondResponse.body());

        assertEquals(1,
                secondJson.read("$.items.length()", Integer.class));

        assertEquals(secondProduct.getId().toString(),
                secondJson.read("$.items[0].productId", String.class));

        assertNull(secondJson.read("$.invoiceId"));

        var adminResponse = request(
                "GET", path, admin, null);

        assertStatus(200, adminResponse);

        var adminJson = JsonPath.parse(adminResponse.body());

        assertEquals(2,
                adminJson.read("$.items.length()", Integer.class));

        assertNotNull(adminJson.read("$.invoiceId"));
    }

    @Test
    void getOrderItems_enforcesRoleAndVendorVisibility()
            throws Exception {

        UUID id = placeOrder(
                customer,
                twoProductOrderJson(
                        firstProduct, 1,
                        secondProduct, 1));

        String path = ORDERS + "/" + id + "/items";

        var customerResponse = request(
                "GET", path, customer, null);

        assertStatus(200, customerResponse);

        assertEquals(2, JsonPath.parse(customerResponse.body())
                .read("$.length()", Integer.class));

        var adminResponse = request(
                "GET", path, admin, null);

        assertStatus(200, adminResponse);

        assertEquals(2, JsonPath.parse(adminResponse.body())
                .read("$.length()", Integer.class));

        var vendorResponse = request(
                "GET", path, firstVendor, null);

        assertStatus(200, vendorResponse);

        var vendorJson = JsonPath.parse(vendorResponse.body());

        assertEquals(1, vendorJson.read("$.length()", Integer.class));

        assertEquals(firstProduct.getId().toString(),
                vendorJson.read("$[0].productId", String.class));

        assertStatus(403, request(
                "GET", path, otherCustomer, null));

        assertStatus(403, request(
                "GET", path, unrelatedVendor, null));

        assertStatus(403, request(
                "GET", path, staff, null));

        assertStatus(401, request(
                "GET", path, null, null));

        assertStatus(404, request(
                "GET", ORDERS + "/" + UUID.randomUUID() + "/items",
                customer, null));
    }

    @Test
    void updateStatus_onlyStaffAndAdminCanUpdate()
            throws Exception {

        UUID id = placeOrder(
                customer, orderJson(firstProduct, 2));

        assertStatus(401, updateStatus(id, null, "PAID"));

        assertStatus(403, updateStatus(id, customer, "PAID"));

        assertStatus(403, updateStatus(id, firstVendor, "PAID"));

        assertStatus(400, updateStatus(id, staff, "SHIPPED"));

        assertStatus(200, updateStatus(id, staff, "PAID"));

        assertStatus(200, updateStatus(id, admin, "SHIPPED"));

        assertStatus(400, updateStatus(id, staff, "CANCELLED"));

        assertEquals(8, stock(firstProduct));

        var delivered = updateStatus(id, staff, "DELIVERED");

        assertStatus(200, delivered);

        assertEquals("DELIVERED",
                JsonPath.parse(delivered.body())
                        .read("$.status", String.class));

        assertStatus(400, updateStatus(id, admin, "CANCELLED"));

        assertEquals(8, stock(firstProduct));
    }

    @Test
    void updateStatus_cancelPlacedOrder_restoresStockOnce()
            throws Exception {

        UUID id = placeOrder(
                customer, orderJson(firstProduct, 2));

        assertEquals(8, stock(firstProduct));

        assertStatus(200, updateStatus(id, staff, "CANCELLED"));

        assertEquals(10, stock(firstProduct));

        assertStatus(400, updateStatus(id, admin, "CANCELLED"));

        assertEquals(10, stock(firstProduct));
    }

    @Test
    void updateStatus_cancelPaidOrder_restoresAllStockOnce()
            throws Exception {

        UUID id = placeOrder(
                customer,
                twoProductOrderJson(
                        firstProduct, 2,
                        secondProduct, 3));

        assertStatus(200, updateStatus(id, staff, "PAID"));

        assertStatus(200, updateStatus(id, admin, "CANCELLED"));

        assertEquals(10, stock(firstProduct));
        assertEquals(8, stock(secondProduct));

        assertStatus(400, updateStatus(id, staff, "CANCELLED"));

        assertEquals(10, stock(firstProduct));
        assertEquals(8, stock(secondProduct));
    }

    @Test
    void updateStatus_missingOrder_returnsNotFound()
            throws Exception {

        assertStatus(404, updateStatus(
                UUID.randomUUID(), admin, "PAID"));
    }

    @Test
    void placeOrder_invoiceFailure_rollsBackAllWrites()
            throws Exception {

        long ordersBefore = orderRows.count();
        long itemsBefore = itemRows.count();
        long invoicesBefore = invoiceRows.count();

        when(fileWriter.write(any(Invoice.class)))
                .thenAnswer(invocation -> {
                    entityManager.flush();

                    throw new IllegalStateException(
                            "Forced invoice failure");
                });

        var response = request(
                "POST", ORDERS, customer,
                twoProductOrderJson(
                        firstProduct, 2,
                        secondProduct, 3));

        assertStatus(500, response);

        String message = JsonPath.parse(response.body())
                .read("$.message", String.class);

        assertEquals("An unexpected error occurred.", message);

        assertEquals(10, stock(firstProduct));
        assertEquals(8, stock(secondProduct));

        assertEquals(ordersBefore, orderRows.count());
        assertEquals(itemsBefore, itemRows.count());
        assertEquals(invoicesBefore, invoiceRows.count());
    }

    // Helper methods

    private AppUser createUser(Roles role) {
        String email = UUID.randomUUID() + "@example.test";

        return users.saveAndFlush(new AppUser(
                email,
                encoder.encode(PASSWORD),
                role,
                true));
    }

    private Product createProduct(
            AppUser owner,
            String name,
            String price,
            int stock) {

        VendorProfile vendor = new VendorProfile(
                name + "-" + UUID.randomUUID(), owner);

        vendor.setStatus(VendorStatus.APPROVED);

        vendors.saveAndFlush(vendor);

        Product product = new Product();

        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        product.setCategory(Category.TOYS);
        product.setMinAge(3);
        product.setVendor(vendor);

        return products.saveAndFlush(product);
    }

    private int stock(Product product) {
        return products.findById(product.getId())
                .orElseThrow()
                .getStock();
    }

    private UUID placeOrder(AppUser user, String body)
            throws Exception {

        var response = request(
                "POST", ORDERS, user, body);

        assertStatus(201, response);

        return UUID.fromString(
                JsonPath.parse(response.body())
                        .read("$.id", String.class));
    }

    private List<String> orderIds(AppUser user)
            throws Exception {

        var response = request(
                "GET", ORDERS, user, null);

        assertStatus(200, response);

        return JsonPath.parse(response.body()).read("$[*].id");
    }

    private HttpResponse<String> updateStatus(
            UUID orderId,
            AppUser user,
            String status) throws Exception {

        String body = """
                {"status":"%s"}
                """.formatted(status);

        return request(
                "PATCH",
                ORDERS + "/" + orderId + "/status",
                user,
                body);
    }

    private String orderJson(Product product, int quantity) {
        return """
                {
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": %d
                    }
                  ]
                }
                """.formatted(product.getId(), quantity);
    }

    private String twoProductOrderJson(
            Product first,
            int firstQuantity,
            Product second,
            int secondQuantity) {

        return """
                {
                  "items": [
                    {
                      "productId": "%s",
                      "quantity": %d
                    },
                    {
                      "productId": "%s",
                      "quantity": %d
                    }
                  ]
                }
                """.formatted(
                first.getId(),
                firstQuantity,
                second.getId(),
                secondQuantity);
    }

    private HttpResponse<String> request(
            String method,
            String path,
            AppUser user,
            String body) throws Exception {

        var builder = HttpRequest.newBuilder(
                        URI.create("http://localhost:" + port + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json");

        if (user != null) {
            String credentials = user.getEmail() + ":" + PASSWORD;

            String token = Base64.getEncoder()
                    .encodeToString(credentials.getBytes(
                            StandardCharsets.UTF_8));

            builder.header("Authorization", "Basic " + token);
        }

        if (body != null) {
            builder.header("Content-Type", "application/json");
        }

        var publisher = body == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body);

        return client.send(
                builder.method(method, publisher).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private void assertStatus(
            int expected,
            HttpResponse<String> response) {

        assertEquals(expected,
                response.statusCode(),
                response.body());
    }
}
