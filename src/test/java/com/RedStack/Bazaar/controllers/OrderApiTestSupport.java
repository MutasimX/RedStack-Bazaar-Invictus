
package com.RedStack.Bazaar.controllers;

import com.RedStack.Bazaar.enums.Category;
import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.models.Product;
import com.RedStack.Bazaar.models.VendorProfile;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.ProductRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class OrderApiTestSupport {

    private static final String PASSWORD = "Issue95TestPassword!";

    private final AppUserRepository users;
    private final VendorProfileRepository vendors;
    private final ProductRepository products;
    private final PasswordEncoder encoder;
    private final HttpClient client;
    private final String baseUrl;

    OrderApiTestSupport(
            int port,
            AppUserRepository users,
            VendorProfileRepository vendors,
            ProductRepository products,
            PasswordEncoder encoder) {

        this.users = users;
        this.vendors = vendors;
        this.products = products;
        this.encoder = encoder;
        this.client = HttpClient.newHttpClient();
        this.baseUrl = "http://localhost:" + port;
    }

    AppUser createUser(Roles role) {
        String email = UUID.randomUUID() + "@example.test";

        AppUser user = new AppUser(
                email,
                encoder.encode(PASSWORD),
                role,
                true);

        return users.saveAndFlush(user);
    }

    Product createProduct(
            AppUser vendorOwner,
            String name,
            String price,
            int stock) {

        VendorProfile vendor = vendors.saveAndFlush(
                new VendorProfile(
                        name + "-" + UUID.randomUUID(),
                        vendorOwner));

        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStock(stock);
        product.setCategory(Category.TOYS);
        product.setMinAge(3);
        product.setVendor(vendor);

        return products.saveAndFlush(product);
    }

    HttpResponse<String> send(
            String method,
            String path,
            AppUser user,
            String body) throws Exception {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json");

        if (user != null) {
            String credentials = user.getEmail() + ":" + PASSWORD;

            String token = Base64.getEncoder().encodeToString(
                    credentials.getBytes(StandardCharsets.UTF_8));

            builder.header("Authorization", "Basic " + token);
        }

        if (body != null) {
            builder.header("Content-Type", "application/json");
            builder.method(
                    method,
                    HttpRequest.BodyPublishers.ofString(body));
        } else {
            builder.method(
                    method,
                    HttpRequest.BodyPublishers.noBody());
        }

        return client.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    String orderJson(Product product, int quantity) {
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

    String twoProductOrderJson(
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

    static UUID uuidField(String json, String fieldName) {
        Pattern pattern = Pattern.compile(
                "\"" + Pattern.quote(fieldName)
                        + "\"\\s*:\\s*\"([0-9a-fA-F-]{36})\"");

        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) {
            throw new AssertionError(
                    "Missing UUID field: " + fieldName + "\n" + json);
        }

        return UUID.fromString(matcher.group(1));
    }

    static int countOccurrences(String text, String value) {
        int count = 0;
        int index = 0;

        while ((index = text.indexOf(value, index)) >= 0) {
            count++;
            index += value.length();
        }

        return count;
    }
}
