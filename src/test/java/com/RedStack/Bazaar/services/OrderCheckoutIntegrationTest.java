
package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.OrderItemRequest;
import com.RedStack.Bazaar.dto.OrderRequest;
import com.RedStack.Bazaar.dto.OrderResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.OrderStatus;
import com.RedStack.Bazaar.enums.Roles;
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
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:bazaar_order_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "springdoc.api-docs.path=/v3/api-docs",
        "springdoc.swagger-ui.path=/docs",
        "app.admin.email=order-test-admin@example.test",
        "app.admin.password=test-only-password"
})
class OrderCheckoutIntegrationTest {

    @Autowired
    OrderService orders;

    @Autowired
    OrderItemService items;

    @Autowired
    AppUserRepository users;

    @Autowired
    VendorProfileRepository vendors;

    @Autowired
    ProductRepository products;

    @Autowired
    CustomerOrderRepository orderRows;

    @Autowired
    OrderItemRepository itemRows;

    @Autowired
    InvoiceRepository invoiceRows;

    @Autowired
    EntityManager entityManager;

    @MockitoBean
    InvoiceFileWriter fileWriter;

    private AppUser customer;
    private AppUser otherCustomer;
    private AppUser firstVendor;
    private Product firstProduct;
    private Product secondProduct;

    @BeforeEach
    void prepareData() {
        customer = newUser(Roles.CUSTOMER);
        otherCustomer = newUser(Roles.CUSTOMER);
        firstVendor = newUser(Roles.VENDOR);
        AppUser secondVendor = newUser(Roles.VENDOR);

        firstProduct = newProduct(
                firstVendor, "Blocks", "2.500", 5);

        secondProduct = newProduct(
                secondVendor, "Puzzle", "4.000", 4);

        when(fileWriter.write(any(Invoice.class)))
                .thenReturn(Path.of("test-invoice.txt"));
    }

    // Existing test 1
    @Test
    void placeOrder_multipleItems_savesInvoiceAndCapturesPrices() {

        OrderResponse result = orders.placeOrder(
                customer.getEmail(),
                new OrderRequest(List.of(
                        new OrderItemRequest(firstProduct.getId(), 1),
                        new OrderItemRequest(firstProduct.getId(), 2),
                        new OrderItemRequest(secondProduct.getId(), 1)
                )));

        assertEquals(OrderStatus.PLACED, result.status());
        assertEquals(2, result.items().size());

        assertEquals(2, stock(firstProduct));
        assertEquals(3, stock(secondProduct));

        assertTrue(invoiceRows.existsById(result.invoiceId()));

        Product changed = products.findById(
                firstProduct.getId()).orElseThrow();

        changed.setPrice(new BigDecimal("9.000"));
        products.saveAndFlush(changed);

        var line = items.getItems(
                result.id(), firstVendor.getEmail()).get(0);

        assertEquals(3, line.quantity());

        assertEquals(
                0,
                new BigDecimal("2.500").compareTo(line.unitPrice()));

        assertEquals(
                0,
                new BigDecimal("7.500").compareTo(line.lineTotal()));
    }

    // Existing test 2
    @Test
    void getOrder_otherCustomerForbidden_vendorSeesOnlyOwnLine() {

        OrderResponse result = orders.placeOrder(
                customer.getEmail(),
                new OrderRequest(List.of(
                        new OrderItemRequest(firstProduct.getId(), 1),
                        new OrderItemRequest(secondProduct.getId(), 1)
                )));

        var denied = assertThrows(
                ResponseStatusException.class,
                () -> items.getItems(
                        result.id(), otherCustomer.getEmail()));

        assertEquals(HttpStatus.FORBIDDEN, denied.getStatusCode());

        var otherOrder = assertThrows(
                ResponseStatusException.class,
                () -> orders.getOrder(
                        result.id(), otherCustomer.getEmail()));

        assertEquals(
                HttpStatus.FORBIDDEN,
                otherOrder.getStatusCode());

        assertTrue(orders.getOrders(
                otherCustomer.getEmail()).isEmpty());

        var vendorView = orders.getOrder(
                result.id(), firstVendor.getEmail());

        assertEquals(1, vendorView.items().size());

        assertEquals(
                firstProduct.getId(),
                vendorView.items().get(0).productId());

        assertNull(vendorView.invoiceId());
    }

    // Existing test 3
    @Test
    void placeOrder_duplicateLinesExceedStock_returnsConflict() {

        long before = orderRows.count();

        var request = new OrderRequest(List.of(
                new OrderItemRequest(firstProduct.getId(), 3),
                new OrderItemRequest(firstProduct.getId(), 3)
        ));

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.placeOrder(customer.getEmail(), request));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        assertEquals(5, stock(firstProduct));
        assertEquals(before, orderRows.count());
    }

    // Existing test 4
    @Test
    void placeOrder_zeroQuantity_returnsBadRequest() {

        var request = new OrderRequest(List.of(
                new OrderItemRequest(firstProduct.getId(), 0)
        ));

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.placeOrder(customer.getEmail(), request));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        assertEquals(5, stock(firstProduct));
    }

    // Existing test 5
    @Test
    void placeOrder_invoiceFails_rollsBackAllDatabaseWrites() {

        long ordersBefore = orderRows.count();
        long itemsBefore = itemRows.count();
        long invoicesBefore = invoiceRows.count();

        when(fileWriter.write(any(Invoice.class)))
                .thenAnswer(invocation -> {
                    entityManager.flush();
                    throw new IllegalStateException(
                            "Forced invoice failure");
                });

        var error = assertThrows(
                IllegalStateException.class,
                () -> orders.placeOrder(
                        customer.getEmail(), singleItemOrder()));

        assertEquals(
                "Forced invoice failure",
                error.getMessage());

        assertEquals(5, stock(firstProduct));
        assertEquals(ordersBefore, orderRows.count());
        assertEquals(itemsBefore, itemRows.count());
        assertEquals(invoicesBefore, invoiceRows.count());
    }

    // Existing test 6
    @Test
    void updateStatus_cancelPaidOrder_restoresStockExactlyOnce() {

        OrderResponse result = orders.placeOrder(
                customer.getEmail(), singleItemOrder());

        orders.updateStatus(result.id(), OrderStatus.PAID);
        orders.updateStatus(result.id(), OrderStatus.CANCELLED);

        assertEquals(5, stock(firstProduct));

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.updateStatus(
                        result.id(), OrderStatus.CANCELLED));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        assertEquals(5, stock(firstProduct));
    }

    // Existing test 7
    @Test
    void updateStatus_shippedOrder_rejectsCancellationAndAllowsDelivery() {

        OrderResponse result = orders.placeOrder(
                customer.getEmail(), singleItemOrder());

        orders.updateStatus(result.id(), OrderStatus.PAID);
        orders.updateStatus(result.id(), OrderStatus.SHIPPED);

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.updateStatus(
                        result.id(), OrderStatus.CANCELLED));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        assertEquals(3, stock(firstProduct));

        assertEquals(
                OrderStatus.DELIVERED,
                orders.updateStatus(
                        result.id(), OrderStatus.DELIVERED).status());
    }

    // New test 8
    @Test
    void placeOrder_emptyItems_returnsBadRequest() {

        var request = new OrderRequest(List.of());

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.placeOrder(customer.getEmail(), request));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        assertEquals(5, stock(firstProduct));
    }

    // New test 9
    @Test
    void placeOrder_missingProduct_returnsNotFound() {

        var request = new OrderRequest(List.of(
                new OrderItemRequest(UUID.randomUUID(), 1)
        ));

        long before = orderRows.count();

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.placeOrder(customer.getEmail(), request));

        assertEquals(
                HttpStatus.NOT_FOUND,
                error.getStatusCode());

        assertEquals(before, orderRows.count());
        assertEquals(5, stock(firstProduct));
    }

    // New test 10
    @Test
    void placeOrder_aggregatedQuantityOverflow_returnsBadRequest() {

        var request = new OrderRequest(List.of(
                new OrderItemRequest(
                        firstProduct.getId(), Integer.MAX_VALUE),
                new OrderItemRequest(
                        firstProduct.getId(), Integer.MAX_VALUE)
        ));

        long before = orderRows.count();

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.placeOrder(customer.getEmail(), request));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        assertEquals(before, orderRows.count());
        assertEquals(5, stock(firstProduct));
    }

    // New test 11
    @Test
    void updateStatus_cancelPlacedOrder_restoresStock() {

        OrderResponse result = orders.placeOrder(
                customer.getEmail(), singleItemOrder());

        assertEquals(3, stock(firstProduct));

        OrderResponse cancelled = orders.updateStatus(
                result.id(), OrderStatus.CANCELLED);

        assertEquals(
                OrderStatus.CANCELLED,
                cancelled.status());

        assertEquals(5, stock(firstProduct));
    }

    // New test 12
    @Test
    void updateStatus_invalidTransition_returnsBadRequest() {

        OrderResponse result = orders.placeOrder(
                customer.getEmail(), singleItemOrder());

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.updateStatus(
                        result.id(), OrderStatus.SHIPPED));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        assertEquals(
                OrderStatus.PLACED,
                orders.getOrder(
                        result.id(), customer.getEmail()).status());

        assertEquals(3, stock(firstProduct));
    }

    // New test 13
    @Test
    void getOrder_missingOrder_returnsNotFound() {

        var error = assertThrows(
                ResponseStatusException.class,
                () -> orders.getOrder(
                        UUID.randomUUID(), customer.getEmail()));

        assertEquals(
                HttpStatus.NOT_FOUND,
                error.getStatusCode());
    }

    // New test 14
    @Test
    void getOrder_adminCanSeeAllVendorLinesAndInvoice() {

        AppUser admin = newUser(Roles.ADMIN);

        OrderResponse created = orders.placeOrder(
                customer.getEmail(),
                new OrderRequest(List.of(
                        new OrderItemRequest(firstProduct.getId(), 1),
                        new OrderItemRequest(secondProduct.getId(), 1)
                )));

        OrderResponse adminView = orders.getOrder(
                created.id(), admin.getEmail());

        assertEquals(2, adminView.items().size());

        assertEquals(
                created.invoiceId(),
                adminView.invoiceId());

        assertNotNull(adminView.invoiceId());
    }

    // Helpers

    private OrderRequest singleItemOrder() {
        return new OrderRequest(List.of(
                new OrderItemRequest(firstProduct.getId(), 2)
        ));
    }

    private AppUser newUser(Roles role) {
        String email = UUID.randomUUID() + "@example.test";

        return users.saveAndFlush(
                new AppUser(email, "test-fixture", role, true));
    }

    private Product newProduct(
            AppUser owner,
            String name,
            String price,
            int stock) {

        VendorProfile vendor = vendors.saveAndFlush(
                new VendorProfile(name + " Shop", owner));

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
}
