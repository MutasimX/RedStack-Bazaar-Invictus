package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.*;
import com.jayway.jsonpath.JsonPath;
import org.aopalliance.intercept.MethodInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.aop.framework.Advised;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:bazaar_concurrency_tests;DB_CLOSE_DELAY=-1",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=sa",
                "spring.datasource.password=",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.show-sql=false",
                "springdoc.api-docs.path=/v3/api-docs",
                "springdoc.swagger-ui.path=/docs",
                "app.admin.email=concurrency-admin@example.test",
                "app.admin.password=ConcurrencyTestPassword!",
                "app.demo.enabled=false"
        }
)

@Import(OrderConcurrencyIntegrationTest.InvoiceTestConfig.class)
class OrderConcurrencyIntegrationTest {

    private static final String PASSWORD =
            "ConcurrencyTestPassword!";

    @TempDir
    static Path invoiceDirectory;

    @LocalServerPort
    private int port;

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

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private AppUser firstCustomer;
    private AppUser secondCustomer;
    private Product product;

    private long versionBefore;
    private long ordersBefore;
    private long itemsBefore;
    private long invoicesBefore;
    private long filesBefore;

    @TestConfiguration
    static class InvoiceTestConfig {

        @Bean
        @Primary
        InvoiceFileWriter testInvoiceFileWriter() {
            return new InvoiceFileWriter(invoiceDirectory);
        }
    }

    @BeforeEach
    void setUp() throws Exception {

        String uniqueId = UUID.randomUUID().toString();

        firstCustomer = createUser(
                "customer-one-" + uniqueId,
                Roles.CUSTOMER
        );

        secondCustomer = createUser(
                "customer-two-" + uniqueId,
                Roles.CUSTOMER
        );

        AppUser vendorUser = createUser(
                "vendor-" + uniqueId,
                Roles.VENDOR
        );

        VendorProfile vendor = vendors.saveAndFlush(
                new VendorProfile("Concurrency Shop", vendorUser)
        );

        Product newProduct = new Product();

        newProduct.setName("Last Unit " + uniqueId);
        newProduct.setPrice(new BigDecimal("10.000"));
        newProduct.setStock(1);
        newProduct.setCategory(Category.TOYS);
        newProduct.setMinAge(3);
        newProduct.setVendor(vendor);

        product = products.saveAndFlush(newProduct);

        versionBefore = product.getVersion();
        ordersBefore = orders.count();
        itemsBefore = orderItems.count();
        invoicesBefore = invoices.count();
        filesBefore = countInvoiceFiles();

        assertEquals(1, product.getStock());
    }

    @RepeatedTest(5)
    void placeOrder_twoCustomersBuyLastUnit_onlyOneSucceeds()
            throws Exception {

        CyclicBarrier productReadBarrier = new CyclicBarrier(2);

        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);

        ExecutorService executor = Executors.newFixedThreadPool(2);

        UUID productId = product.getId();

        // Intercept the existing Spring Data repository proxy.
        // Both transactions must read the same product version
        // before either transaction continues checkout.
        MethodInterceptor interceptor = invocation -> {

            Object result = invocation.proceed();

            if (invocation.getMethod().getName()
                    .equals("findByIdWithOptimisticLock")
                    && invocation.getArguments().length == 1
                    && productId.equals(invocation.getArguments()[0])) {

                Optional<?> loadedProduct = (Optional<?>) result;

                Product currentProduct =
                        (Product) loadedProduct.orElseThrow();

                assertEquals(1, currentProduct.getStock());

                assertEquals(
                        versionBefore,
                        currentProduct.getVersion().longValue()
                );

                productReadBarrier.await(15, TimeUnit.SECONDS);
            }

            return result;
        };

        assertInstanceOf(Advised.class, products);

        Advised repositoryProxy = (Advised) products;

        HttpResponse<String> firstResponse;
        HttpResponse<String> secondResponse;

        boolean adviceAdded = false;

        try {

            repositoryProxy.addAdvice(0, interceptor);
            adviceAdded = true;

            Future<HttpResponse<String>> firstFuture =
                    executor.submit(() -> {

                        readyLatch.countDown();

                        if (!startLatch.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                    "First checkout timed out"
                            );
                        }

                        return checkout(firstCustomer);
                    });

            Future<HttpResponse<String>> secondFuture =
                    executor.submit(() -> {

                        readyLatch.countDown();

                        if (!startLatch.await(10, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                    "Second checkout timed out"
                            );
                        }

                        return checkout(secondCustomer);
                    });

            assertTrue(
                    readyLatch.await(10, TimeUnit.SECONDS),
                    "Both checkout threads must be ready"
            );

            startLatch.countDown();

            firstResponse = firstFuture.get(
                    40,
                    TimeUnit.SECONDS
            );

            secondResponse = secondFuture.get(
                    40,
                    TimeUnit.SECONDS
            );

        } finally {

            startLatch.countDown();

            executor.shutdownNow();

            try {
                assertTrue(
                        executor.awaitTermination(10, TimeUnit.SECONDS),
                        "Checkout threads must terminate"
                );
            } finally {
                if (adviceAdded) {
                    repositoryProxy.removeAdvice(interceptor);
                }
            }
        }

        List<Integer> statuses = Stream.of(
                        firstResponse.statusCode(),
                        secondResponse.statusCode()
                )
                .sorted()
                .toList();

        assertEquals(
                List.of(201, 409),
                statuses,
                "First response: " + firstResponse.body()
                        + "\nSecond response: " + secondResponse.body()
        );

        boolean firstCustomerWon =
                firstResponse.statusCode() == 201;

        HttpResponse<String> successfulResponse =
                firstCustomerWon ? firstResponse : secondResponse;

        HttpResponse<String> rejectedResponse =
                firstCustomerWon ? secondResponse : firstResponse;

        AppUser winningCustomer =
                firstCustomerWon ? firstCustomer : secondCustomer;

        AppUser losingCustomer =
                firstCustomerWon ? secondCustomer : firstCustomer;

        assertTrue(
                rejectedResponse.body()
                        .contains("Stock changed during this request"),
                rejectedResponse.body()
        );

        verifyCheckout(
                successfulResponse,
                winningCustomer,
                losingCustomer
        );
    }

    @Test
    void placeOrder_productAlreadySoldOut_returnsConflict()
            throws Exception {

        HttpResponse<String> successfulResponse =
                checkout(firstCustomer);

        assertEquals(
                201,
                successfulResponse.statusCode(),
                successfulResponse.body()
        );

        HttpResponse<String> rejectedResponse =
                checkout(secondCustomer);

        assertEquals(
                409,
                rejectedResponse.statusCode(),
                rejectedResponse.body()
        );

        assertTrue(
                rejectedResponse.body().contains("Insufficient stock"),
                rejectedResponse.body()
        );

        verifyCheckout(
                successfulResponse,
                firstCustomer,
                secondCustomer
        );
    }

    private void verifyCheckout(
            HttpResponse<String> response,
            AppUser winningCustomer,
            AppUser losingCustomer
    ) throws Exception {

        assertEquals(201, response.statusCode());

        String orderIdValue = JsonPath.read(
                response.body(),
                "$.id"
        );

        String invoiceIdValue = JsonPath.read(
                response.body(),
                "$.invoiceId"
        );

        String status = JsonPath.read(
                response.body(),
                "$.status"
        );

        List<?> items = JsonPath.read(
                response.body(),
                "$.items"
        );

        String orderedProductId = JsonPath.read(
                response.body(),
                "$.items[0].productId"
        );

        Integer quantity = JsonPath.read(
                response.body(),
                "$.items[0].quantity"
        );

        UUID orderId = UUID.fromString(orderIdValue);
        UUID invoiceId = UUID.fromString(invoiceIdValue);

        assertEquals("PLACED", status);
        assertEquals(1, items.size());
        assertEquals(product.getId().toString(), orderedProductId);
        assertEquals(1, quantity.intValue());

        // Verify stock and optimistic locking version.
        Product updatedProduct = products.findById(product.getId())
                .orElseThrow();

        assertEquals(0, updatedProduct.getStock());
        assertTrue(updatedProduct.getStock() >= 0);

        assertEquals(
                versionBefore + 1,
                updatedProduct.getVersion().longValue()
        );

        // Verify exactly one new order, item and invoice.
        assertEquals(ordersBefore + 1, orders.count());
        assertEquals(itemsBefore + 1, orderItems.count());
        assertEquals(invoicesBefore + 1, invoices.count());

        assertTrue(orders.existsById(orderId));

        // Only the winning customer must have an order.
        var winningOrders =
                orders.findByCustomer_IdOrderByPlacedAtDesc(
                        winningCustomer.getId()
                );

        assertEquals(1, winningOrders.size());
        assertEquals(orderId, winningOrders.get(0).getId());

        assertTrue(
                orders.findByCustomer_IdOrderByPlacedAtDesc(
                        losingCustomer.getId()
                ).isEmpty()
        );

        // Verify the invoice belongs to the successful order.
        Invoice invoice = invoices.findByOrder_Id(orderId)
                .orElseThrow();

        assertEquals(invoiceId, invoice.getId());
        assertNotNull(invoice.getFilePath());

        // Verify the real invoice file.
        Path invoiceFile = Path.of(invoice.getFilePath())
                .toAbsolutePath()
                .normalize();

        assertTrue(
                invoiceFile.startsWith(
                        invoiceDirectory.toAbsolutePath().normalize()
                )
        );

        assertTrue(Files.isRegularFile(invoiceFile));

        assertTrue(
                Files.readString(invoiceFile)
                        .contains(invoice.getInvoiceNumber())
        );

        // No duplicate invoice files.
        assertEquals(filesBefore + 1, countInvoiceFiles());
    }

    private AppUser createUser(String name, Roles role) {

        AppUser user = new AppUser(
                name + "@example.test",
                passwordEncoder.encode(PASSWORD),
                role,
                true
        );

        return users.saveAndFlush(user);
    }

    private HttpResponse<String> checkout(AppUser customer)
            throws Exception {

        String credentials =
                customer.getEmail() + ":" + PASSWORD;

        String authorization = Base64.getEncoder()
                .encodeToString(
                        credentials.getBytes(StandardCharsets.UTF_8)
                );

        String requestBody = """
                {
                    "items": [
                        {
                            "productId": "%s",
                            "quantity": 1
                        }
                    ]
                }
                """.formatted(product.getId());

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(
                        "http://localhost:" + port + "/api/orders"
                ))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Basic " + authorization)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        return httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    private long countInvoiceFiles() throws Exception {

        try (Stream<Path> files = Files.list(invoiceDirectory)) {
            return files.filter(Files::isRegularFile).count();
        }
    }
}