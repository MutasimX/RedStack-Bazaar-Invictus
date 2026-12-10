package com.RedStack.Bazaar.config;

import com.RedStack.Bazaar.dto.OrderItemRequest;
import com.RedStack.Bazaar.dto.OrderRequest;
import com.RedStack.Bazaar.dto.ProductRequest;
import com.RedStack.Bazaar.dto.ScanRequest;
import com.RedStack.Bazaar.dto.VendorProfileResponse;
import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.enums.VendorStatus;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.CustomerOrderRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.repositories.ScanRecordRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import com.RedStack.Bazaar.services.OrderService;
import com.RedStack.Bazaar.services.ProductService;
import com.RedStack.Bazaar.services.ScanService;
import com.RedStack.Bazaar.services.VendorProfileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

// Runs only when app.demo.enabled=true. AdminSeeder still creates the admin.
@Component
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final AppUserRepository users;
    private final VendorProfileRepository vendors;
    private final ProductRepository products;
    private final CustomerOrderRepository orders;
    private final VendorProfileService vendorProfileService;
    private final ProductService productService;
    private final OrderService orderService;
    private final ScanService scanService;
    private final ScanRecordRepository scans;
    private final PasswordEncoder passwordEncoder;
    private final String demoPassword;

    public DemoDataSeeder(AppUserRepository users,
                          VendorProfileRepository vendors,
                          ProductRepository products,
                          CustomerOrderRepository orders,
                          VendorProfileService vendorProfileService,
                          ProductService productService,
                          OrderService orderService,
                          ScanService scanService,
                          ScanRecordRepository scans,
                          PasswordEncoder passwordEncoder,
                          @Value("${app.demo.password}") String demoPassword) {
        this.users = users;
        this.vendors = vendors;
        this.products = products;
        this.orders = orders;
        this.vendorProfileService = vendorProfileService;
        this.productService = productService;
        this.orderService = orderService;
        this.scanService = scanService;
        this.scans = scans;
        this.passwordEncoder = passwordEncoder;
        this.demoPassword = demoPassword;
    }

    @Override
    public void run(String... args) {
        if (demoPassword.isBlank()) {
            throw new IllegalStateException("DEMO_PASSWORD must be set in ..env");
        }

        // 1. Users: one per role (ADMIN comes from AdminSeeder)
        createUser("staff@redstack.om", Roles.STAFF);
        createUser("customer1@redstack.om", Roles.CUSTOMER);
        createUser("customer2@redstack.om", Roles.CUSTOMER);

        // 2. Three vendors with APPROVED shops
        VendorProfile fashion = createVendor("vendor1@redstack.om", "Muscat Fashion");
        VendorProfile tech = createVendor("vendor2@redstack.om", "Oman Tech");
        VendorProfile home = createVendor("vendor3@redstack.om", "Home and Play");

        // 3. Products: only when the table is empty
        if (products.count() == 0) {
            seedProducts(fashion, tech, home);
            log.info("Demo products created");
        }

        // 4. Orders (invoices are created by OrderService): only when empty
        if (orders.count() == 0) {
            seedOrders();
            log.info("Demo orders and invoices created");
        }

        // 5. Scans (stock is added by ScanService): only when empty
        if (scans.count() == 0) {
            seedScans();
            log.info("Demo scans created");
        }
    }

    private AppUser createUser(String email, Roles role) {
        return users.findByEmailIgnoreCase(email).orElseGet(() -> {
            String hash = passwordEncoder.encode(demoPassword);
            log.info("Demo {} account created for {}", role, email);
            return users.save(new AppUser(email, hash, role, true));
        });
    }

    private VendorProfile createVendor(String email, String shopName) {
        AppUser owner = createUser(email, Roles.VENDOR);
        if (vendors.findByOwner_Id(owner.getId()).isEmpty()) {
            VendorProfileResponse shop = vendorProfileService.createPendingShop(owner, shopName);
            vendorProfileService.updateStatus(shop.id(), VendorStatus.APPROVED);
        }
        return vendors.findByOwner_Id(owner.getId()).orElseThrow();
    }

    private void seedProducts(VendorProfile fashion, VendorProfile tech, VendorProfile home) {
        // CLOTHES: need a size (XS, S, M, L, XL, XXL)
        clothes(fashion, "Cotton Dishdasha", "18.500", 40, "L");
        clothes(fashion, "Embroidered Kumma", "6.000", 25, "M");
        clothes(fashion, "Linen Shirt", "9.750", 30, "S");
        clothes(fashion, "Winter Jacket", "24.000", 3, "XL");   // low stock
        clothes(fashion, "Sports T-Shirt", "4.500", 50, "M");

        // ELECTRONICS: need warranty months (1 or more)
        electronics(tech, "Wireless Earbuds", "19.900", 35, 12);
        electronics(tech, "Smartphone 128GB", "120.000", 15, 24);
        electronics(tech, "Laptop 14 inch", "260.000", 8, 24);
        electronics(tech, "Smart Watch", "45.000", 2, 12);      // low stock
        electronics(tech, "Power Bank", "8.500", 60, 6);

        // FURNITURE: need a material
        furniture(home, "Oak Dining Table", "150.000", 6, "Oak wood");
        furniture(home, "Office Chair", "55.000", 20, "Mesh and steel");
        furniture(home, "Bookshelf", "38.000", 12, "Pine wood");
        furniture(home, "Majlis Cushion Set", "75.000", 4, "Velvet");   // low stock
        furniture(home, "Bedside Table", "22.000", 18, "MDF");

        // TOYS: need a minimum age (0 to 18)
        toys(home, "Building Blocks 500pcs", "12.000", 40, 6);
        toys(home, "Remote Control Car", "16.500", 22, 8);
        toys(home, "Soft Teddy Bear", "5.000", 45, 0);
        toys(home, "Puzzle 1000pcs", "7.500", 3, 12);           // low stock
        toys(home, "Board Game Classic", "10.000", 25, 10);
    }

    private void clothes(VendorProfile vendor, String name, String price, int stock, String size) {
        save(vendor, new ProductRequest(name, name, new BigDecimal(price), stock,
                Category.CLOTHES, size, null, null, null));
    }

    private void electronics(VendorProfile vendor, String name, String price, int stock, int warranty) {
        save(vendor, new ProductRequest(name, name, new BigDecimal(price), stock,
                Category.ELECTRONICS, null, warranty, null, null));
    }

    private void furniture(VendorProfile vendor, String name, String price, int stock, String material) {
        save(vendor, new ProductRequest(name, name, new BigDecimal(price), stock,
                Category.FURNITURE, null, null, material, null));
    }

    private void toys(VendorProfile vendor, String name, String price, int stock, int minAge) {
        save(vendor, new ProductRequest(name, name, new BigDecimal(price), stock,
                Category.TOYS, null, null, null, minAge));
    }

    // Goes through ProductService, so the category rules (F5) are checked
    private void save(VendorProfile vendor, ProductRequest request) {
        productService.createProduct(request, vendor);
    }

    private void seedOrders() {
        // Only use products with plenty of stock, so the low-stock ones stay below 5
        List<Product> inStock = products.findAll().stream()
                .filter(product -> product.getStock() >= 10)
                .toList();

        // Goes through OrderService: stock is reduced and an invoice is created
        orderService.placeOrder("customer1@redstack.om", new OrderRequest(List.of(
                new OrderItemRequest(inStock.get(0).getId(), 2),
                new OrderItemRequest(inStock.get(1).getId(), 1))));

        orderService.placeOrder("customer2@redstack.om", new OrderRequest(List.of(
                new OrderItemRequest(inStock.get(2).getId(), 1),
                new OrderItemRequest(inStock.get(3).getId(), 3),
                new OrderItemRequest(inStock.get(4).getId(), 1))));
    }

    // Goes through ScanService: the sequence is checked, stock goes up and a ScanRecord is saved
    private void seedScans() {
        // Only scan products with plenty of stock, so the low-stock ones stay below 5
        List<Product> inStock = products.findAll().stream()
                .filter(product -> product.getStock() >= 10)
                .toList();

        String staff = "staff@redstack.om";
        String sourceIp = "127.0.0.1";

        scanService.receiveDelivery(new ScanRequest(inStock.get(0).getId(), "abbcc"), staff, sourceIp);      // [2, 6]    -> +8
        scanService.receiveDelivery(new ScanRequest(inStock.get(1).getId(), "aa"), staff, sourceIp);         // [1]       -> +1
        scanService.receiveDelivery(new ScanRequest(inStock.get(2).getId(), "abcdabcdab"), staff, sourceIp); // [2, 7, 7] -> +16
    }
}