package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.dto.InvoiceResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.CustomerOrder;
import com.RedStack.Bazaar.models.Invoice;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.repositories.InvoiceRepository;
import com.RedStack.Bazaar.rules.CategoryRule;
import com.RedStack.Bazaar.rules.ClothesRule;
import com.RedStack.Bazaar.rules.ElectronicsRule;
import com.RedStack.Bazaar.rules.FurnitureRule;
import com.RedStack.Bazaar.rules.ToysRule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InvoiceServiceTest {

    private Map<Category, CategoryRule> rules;
    private InvoiceService service;
    private CustomerOrder order;

    @TempDir
    Path tempFolder;

    @BeforeEach
    void setUp() {
        rules = Map.of(
                Category.CLOTHES, new ClothesRule(),
                Category.ELECTRONICS, new ElectronicsRule(),
                Category.FURNITURE, new FurnitureRule(),
                Category.TOYS, new ToysRule());

        // Repository and file writer are not needed for the calculations
        service = new InvoiceService(null, null, rules);

        AppUser customer = new AppUser("customer@redstack.om", "hash", Roles.CUSTOMER, true);
        order = new CustomerOrder(customer);
    }

    @Test
    void mixedCategoriesAddTheirOwnFees() {
        order.addItem(product(Category.ELECTRONICS, "100.000"), 1); // 2% of 100 = 2.000
        order.addItem(product(Category.FURNITURE, "50.000"), 2);    // one line  = 5.000
        order.addItem(product(Category.TOYS, "10.000"), 1);         // no fee    = 0
        order.addItem(product(Category.CLOTHES, "8.000"), 1);       // no fee    = 0

        assertEquals(new BigDecimal("7.000"), service.calculateFees(order.getItems()));
    }

    @Test
    void createForCalculatesTheInvoiceTotals() {
        // Arrange: a fake repository that returns what it is given, and a writer using a temp folder
        InvoiceRepository repository = mock(InvoiceRepository.class);
        when(repository.save(any(Invoice.class))).thenAnswer(call -> call.getArgument(0));
        InvoiceService realService = new InvoiceService(repository, new InvoiceFileWriter(tempFolder), rules);

        order.addItem(product(Category.ELECTRONICS, "100.000"), 1); // line 100.000, fee 2.000
        order.addItem(product(Category.FURNITURE, "50.000"), 2);    // line 100.000, fee 5.000
        order.addItem(product(Category.TOYS, "10.000"), 1);         // line  10.000, fee 0

        // Act
        Invoice invoice = realService.createFor(order);

        // Assert: subtotal 210, fees 7, VAT 5% of 217 = 10.850, total 227.850
        assertEquals(new BigDecimal("210.000"), invoice.getSubtotal());
        assertEquals(new BigDecimal("7.000"), invoice.getFees());
        assertEquals(new BigDecimal("10.850"), invoice.getVat());
        assertEquals(new BigDecimal("227.850"), invoice.getTotal());
        assertTrue(Files.exists(Path.of(invoice.getFilePath())));
    }

    @Test
    void customerCannotSeeAnotherCustomersInvoice() {
        InvoiceService realService = serviceReturning(invoiceFor(order));

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> realService.getInvoice(UUID.randomUUID(), "someone.else@redstack.om", false));

        assertEquals(403, error.getStatusCode().value());
    }

    @Test
    void ownerAndAdminCanSeeTheInvoice() {
        InvoiceService realService = serviceReturning(invoiceFor(order));

        InvoiceResponse asOwner = realService.getInvoice(UUID.randomUUID(), "customer@redstack.om", false);
        InvoiceResponse asAdmin = realService.getInvoice(UUID.randomUUID(), "admin@redstack.om", true);

        assertEquals("INV-2026-000001", asOwner.invoiceNumber());
        assertEquals("INV-2026-000001", asAdmin.invoiceNumber());
    }

    @Test
    void missingInvoiceReturns404() {
        InvoiceRepository repository = mock(InvoiceRepository.class);
        when(repository.findById(any(UUID.class))).thenReturn(Optional.empty());
        InvoiceService realService = new InvoiceService(repository, null, rules);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> realService.getInvoice(UUID.randomUUID(), "customer@redstack.om", false));

        assertEquals(404, error.getStatusCode().value());
    }

    @Test
    void subtotalAddsEveryLineTotal() {
        order.addItem(product(Category.TOYS, "10.000"), 2);    // 20.000
        order.addItem(product(Category.CLOTHES, "5.500"), 1);  //  5.500

        assertEquals(new BigDecimal("25.500"), service.calculateSubtotal(order.getItems()));
    }

    @Test
    void electronicsPayTwoPercentWarrantyFee() {
        order.addItem(product(Category.ELECTRONICS, "100.000"), 1);

        assertEquals(new BigDecimal("2.000"), service.calculateFees(order.getItems()));
    }

    @Test
    void furniturePaysFiveOmrPerOrderLine() {
        order.addItem(product(Category.FURNITURE, "50.000"), 3);
        order.addItem(product(Category.FURNITURE, "20.000"), 1);

        assertEquals(new BigDecimal("10.000"), service.calculateFees(order.getItems()));
    }

    @Test
    void clothesAndToysHaveNoFee() {
        order.addItem(product(Category.CLOTHES, "8.000"), 1);
        order.addItem(product(Category.TOYS, "12.000"), 1);

        assertEquals(0, BigDecimal.ZERO.compareTo(service.calculateFees(order.getItems())));
    }

    @Test
    void vatIsFivePercentOfSubtotalPlusFees() {
        BigDecimal vat = service.calculateVat(new BigDecimal("100.000"), new BigDecimal("5.000"));

        assertEquals(new BigDecimal("5.250"), vat);
    }

    @Test
    void invoiceNumberHasTheRequiredFormat() {
        String number = service.nextInvoiceNumber();

        assertTrue(number.matches("INV-\\d{4}-\\d{6}"), "Unexpected format: " + number);
    }

    @Test
    void numberingContinuesAfterTheHighestNumberWhenThereIsAGap() {
        // Saved invoices are 1, 2 and 4 (number 3 was rolled back), so count() would be 3
        InvoiceRepository repository = mock(InvoiceRepository.class);
        when(repository.count()).thenReturn(3L);
        when(repository.findHighestInvoiceNumber()).thenReturn(Optional.of("INV-2026-000004"));
        InvoiceService restarted = new InvoiceService(repository, null, rules);

        restarted.initCounter(); // what Spring does on startup

        assertTrue(restarted.nextInvoiceNumber().endsWith("-000005"));
    }

    @Test
    void numberingStartsAtOneWhenThereAreNoInvoices() {
        InvoiceRepository repository = mock(InvoiceRepository.class);
        when(repository.findHighestInvoiceNumber()).thenReturn(Optional.empty());
        InvoiceService fresh = new InvoiceService(repository, null, rules);

        fresh.initCounter();

        assertTrue(fresh.nextInvoiceNumber().endsWith("-000001"));
    }

    @Test
    void builderRefusesAnInvoiceWithoutTotal() {
        Invoice.Builder builder = new Invoice.Builder()
                .order(order)
                .invoiceNumber("INV-2026-000001")
                .subtotal(BigDecimal.ONE)
                .fees(BigDecimal.ZERO)
                .vat(BigDecimal.ZERO);

        assertThrows(NullPointerException.class, builder::build);
    }

    private InvoiceService serviceReturning(Invoice invoice) {
        InvoiceRepository repository = mock(InvoiceRepository.class);
        when(repository.findById(any(UUID.class))).thenReturn(Optional.of(invoice));
        return new InvoiceService(repository, null, rules);
    }

    private Invoice invoiceFor(CustomerOrder customerOrder) {
        return new Invoice.Builder()
                .order(customerOrder)
                .invoiceNumber("INV-2026-000001")
                .subtotal(new BigDecimal("10.000"))
                .fees(BigDecimal.ZERO)
                .vat(new BigDecimal("0.500"))
                .total(new BigDecimal("10.500"))
                .build();
    }

    private Product product(Category category, String price) {
        Product product = new Product();
        product.setName(category + " item");
        product.setCategory(category);
        product.setPrice(new BigDecimal(price));
        return product;
    }
}
