package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.OrderItemRequest;
import com.RedStack.Bazaar.dto.OrderRequest;
import com.RedStack.Bazaar.dto.OrderResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.enums.VendorStatus;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.ScanRecord;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.CustomerOrderRepository;
import com.RedStack.Bazaar.repositories.InvoiceRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.repositories.ScanRecordRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Products with orders or inventory scans can't be deleted; products without either can be removed.
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:bazaar_product_cascade_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "springdoc.api-docs.path=/v3/api-docs",
        "springdoc.swagger-ui.path=/docs",
        "app.admin.email=cascade-test-admin@example.test",
        "app.admin.password=test-only-password",
        "app.demo.enabled=false"
})
class ProductCascadeDeleteIntegrationTest {

    @Autowired ProductService productService;
    @Autowired OrderService orders;
    @Autowired AppUserRepository users;
    @Autowired VendorProfileRepository vendors;
    @Autowired ProductRepository products;
    @Autowired CustomerOrderRepository orderRows;
    @Autowired InvoiceRepository invoiceRows;
    @Autowired ScanRecordRepository scanRows;
    @Autowired TransactionTemplate tx;
    @Autowired MockMvc mockMvc;
    @Autowired PasswordEncoder passwordEncoder;

    @MockitoBean InvoiceFileWriter fileWriter;

    private AppUser admin;
    private AppUser customer;
    private Product doomed;
    private Product kept;

    @BeforeEach
    void prepareData() {
        admin = newUser(Roles.ADMIN);
        customer = newUser(Roles.CUSTOMER);
        doomed = newProduct(newUser(Roles.VENDOR), "Doomed", "2.000", 10);
        kept = newProduct(newUser(Roles.VENDOR), "Kept", "3.000", 10);
        when(fileWriter.write(any(Invoice.class))).thenReturn(Path.of("invoice-test.txt"));
    }

    @Test
    void deleteProduct_withOrders_returns409AndChangesNothing() {
        OrderResponse onlyDoomed = orders.placeOrder(customer.getEmail(),
                new OrderRequest(List.of(new OrderItemRequest(doomed.getId(), 1))));
        OrderResponse mixed = orders.placeOrder(customer.getEmail(),
                new OrderRequest(List.of(
                        new OrderItemRequest(doomed.getId(), 2),
                        new OrderItemRequest(kept.getId(), 1))));
        UUID scanId = newScan(doomed);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> productService.deleteProduct(doomed.getId(), admin));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());

        // The product, its scan, both orders and both invoices are all still there
        assertTrue(products.existsById(doomed.getId()));
        assertTrue(scanRows.existsById(scanId));
        assertTrue(orderRows.existsById(onlyDoomed.id()));
        assertTrue(invoiceRows.findByOrder_Id(onlyDoomed.id()).isPresent());
        assertTrue(invoiceRows.findByOrder_Id(mixed.id()).isPresent());

        // The mixed order still has both of its lines
        tx.executeWithoutResult(status ->
                assertEquals(2, orderRows.findById(mixed.id()).orElseThrow().getItems().size()));
    }

    @Test
    void deleteProduct_withInventoryScanHistory_vendorOwnerReturns409AndPreservesData() throws Exception {
        UUID scanId = newScan(doomed);
        int stockBefore = doomed.getStock();
        AppUser vendorOwner = doomed.getVendor().getOwner();

        deleteRequest(doomed, vendorOwner).andExpect(status().isConflict());
        Product remaining = products.findById(doomed.getId()).orElseThrow();
        assertEquals(stockBefore, remaining.getStock());
        assertTrue(scanRows.existsById(scanId));
        assertTrue(products.existsById(kept.getId()));
    }

    @Test
    void deleteProduct_withInventoryScanHistory_adminReturns409AndPreservesData() throws Exception {
        UUID scanId = newScan(doomed);
        int stockBefore = doomed.getStock();

        deleteRequest(doomed, admin).andExpect(status().isConflict());
        Product remaining = products.findById(doomed.getId()).orElseThrow();
        assertEquals(stockBefore, remaining.getStock());
        assertTrue(scanRows.existsById(scanId));
        assertTrue(products.existsById(kept.getId()));
    }

    @Test
    void deleteProduct_withoutOrdersOrScans_deletesProduct() throws Exception {
        deleteRequest(doomed, admin).andExpect(status().isNoContent());

        assertFalse(products.existsById(doomed.getId()));
        assertTrue(products.existsById(kept.getId()));
    }

    private ResultActions deleteRequest(Product product, AppUser actor)
            throws Exception {
        String token = Base64.getEncoder().encodeToString(
                (actor.getEmail() + ":test-fixture").getBytes(StandardCharsets.UTF_8));
        return mockMvc.perform(delete("/api/products/" + product.getId())
                .header("Authorization", "Basic " + token));
    }

    private UUID newScan(Product product) {
        ScanRecord scan = new ScanRecord();
        scan.setTimestamp(LocalDateTime.now());
        scan.setSourceIp("127.0.0.1");
        scan.setInput("test");
        scan.setOutput("test");
        scan.setProduct(product);
        scan.setScannedBy(admin);
        return scanRows.saveAndFlush(scan).getId();
    }

    private AppUser newUser(Roles role) {
        return users.saveAndFlush(new AppUser(
                UUID.randomUUID() + "@example.test", passwordEncoder.encode("test-fixture"), role, true));
    }

    private Product newProduct(AppUser owner, String name, String price, int stock) {
        VendorProfile vendor = new VendorProfile(name + " Shop", owner);
        vendor.setStatus(VendorStatus.APPROVED);
        vendor = vendors.saveAndFlush(vendor);
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        product.setCategory(Category.TOYS);
        product.setMinAge(3);
        product.setVendor(vendor);
        return products.saveAndFlush(product);
    }
}
