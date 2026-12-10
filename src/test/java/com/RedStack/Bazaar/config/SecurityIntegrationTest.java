package com.RedStack.Bazaar.config;

import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.enums.VendorStatus;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.repositories.VendorProfileRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:bazaar_security_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "springdoc.api-docs.path=/v3/api-docs",
        "springdoc.swagger-ui.path=/docs",
        "app.admin.email=security-test-admin@example.test",
        "app.admin.password=security-test-only"
})
class SecurityIntegrationTest {

    private static final String ADMIN_EMAIL = "security-test-admin@example.test";
    private static final String PASSWORD = "security-test-only";

    @LocalServerPort int port;
    @Autowired AppUserRepository users;
    @Autowired VendorProfileRepository vendors;
    @Autowired PasswordEncoder encoder;

    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Test
    void publicRoutesDoNotRequireCredentials() throws Exception {
        for (String path : List.of("/api/products", "/docs", "/v3/api-docs")) {
            assertEquals(200, request("GET", path, null, null).statusCode(), path);
        }
        var decode = request("GET", "/api/scanner/decode?input=abbcc", null, null);
        assertEquals(200, decode.statusCode());
        assertEquals(List.of(2, 6), JsonPath.parse(decode.body()).read("$", List.class));
        assertEquals(401, request("POST", "/api/scanner/decode", "{}", null).statusCode());
    }

    @Test
    void registerCustomerStoresBCryptAndRejectsDuplicateEmail() throws Exception {
        String email = newEmail();
        var registration = register(email, Roles.CUSTOMER);
        assertEquals(201, registration.statusCode());
        assertProfile(registration, email, Roles.CUSTOMER);

        AppUser stored = users.findByEmailIgnoreCase(email).orElseThrow();
        assertNotEquals(PASSWORD, stored.getPasswordHash());
        assertTrue(stored.getPasswordHash().startsWith("$2"));
        assertTrue(encoder.matches(PASSWORD, stored.getPasswordHash()));

        assertEquals(409, register(email.toUpperCase(Locale.ROOT), Roles.CUSTOMER).statusCode());
    }

    @Test
    void privilegedRolesCannotSelfRegister() throws Exception {
        for (Roles role : List.of(Roles.ADMIN, Roles.STAFF)) {
            String email = newEmail();
            assertEquals(400, register(email, role).statusCode());
            assertTrue(users.findByEmailIgnoreCase(email).isEmpty());
        }
    }

    @Test
    void protectedProfileRejectsMissingInvalidAndDisabledCredentials() throws Exception {
        AppUser active = saveUser(Roles.CUSTOMER, true);
        AppUser disabled = saveUser(Roles.CUSTOMER, false);
        for (String credentials : Arrays.asList(null, basic(newEmail(), PASSWORD),
                basic(active.getEmail(), "incorrect"), basic(disabled.getEmail(), PASSWORD))) {
            var response = request("GET", "/api/me", null, credentials);
            assertEquals(401, response.statusCode());
            assertTrue(response.headers().firstValue("WWW-Authenticate").orElse("").startsWith("Basic"));
        }
    }

    @Test
    void allRolesCanReadOnlyTheirOwnProfile() throws Exception {
        AppUser other = saveUser(Roles.CUSTOMER, true);
        for (Roles role : Roles.values()) {
            String email = role == Roles.ADMIN ? ADMIN_EMAIL : saveUser(role, true).getEmail();
            var response = request("GET", "/api/me?userId=" + other.getId() + "&email=" + other.getEmail(),
                    null, basic(email, PASSWORD));
            assertEquals(200, response.statusCode());
            assertProfile(response, email, role);
        }
    }

    @Test
    void onlyAdminCanChangeAnotherAccountsRole() throws Exception {
        AppUser target = saveUser(Roles.CUSTOMER, true);
        String path = "/api/admin/users/" + target.getId() + "/role";
        String body = "{\"role\":\"STAFF\"}";
        assertEquals(401, request("PATCH", path, body, null).statusCode());
        assertNonAdminsForbidden(path, body);
        assertEquals(Roles.CUSTOMER, users.findById(target.getId()).orElseThrow().getRole());

        var response = request("PATCH", path, body, basic(ADMIN_EMAIL, PASSWORD));
        assertEquals(200, response.statusCode());
        assertProfile(response, target.getEmail(), Roles.STAFF);
        assertProfile(request("GET", "/api/me", null, basic(target.getEmail(), PASSWORD)),
                target.getEmail(), Roles.STAFF);
    }

    @Test
    void onlyAdminCanApproveOrBlockPendingVendor() throws Exception {
        String email = newEmail();
        var registration = register(email, Roles.VENDOR);
        assertEquals(201, registration.statusCode());
        assertProfile(registration, email, Roles.VENDOR);

        UUID ownerId = users.findByEmailIgnoreCase(email).orElseThrow().getId();
        var shop = vendors.findByOwner_Id(ownerId).orElseThrow();
        assertEquals(VendorStatus.PENDING, shop.getStatus());
        String path = "/api/admin/vendors/" + shop.getId() + "/status";
        assertEquals(401, request("PATCH", path, "{\"status\":\"APPROVED\"}", null).statusCode());
        assertNonAdminsForbidden(path, "{\"status\":\"APPROVED\"}");
        assertEquals(403, request("PATCH", path, "{\"status\":\"APPROVED\"}",
                basic(email, PASSWORD)).statusCode());
        assertEquals(VendorStatus.PENDING, vendors.findById(shop.getId()).orElseThrow().getStatus());

        for (VendorStatus status : List.of(VendorStatus.APPROVED, VendorStatus.BLOCKED)) {
            var response = request("PATCH", path, "{\"status\":\"" + status + "\"}", basic(ADMIN_EMAIL, PASSWORD));
            assertEquals(200, response.statusCode());
            assertEquals(status.name(), JsonPath.parse(response.body()).read("$.status", String.class));
            assertEquals(status, vendors.findById(shop.getId()).orElseThrow().getStatus());
        }
    }

    @Test
    void onlyAdminCanListShopsIncludingPendingOnes() throws Exception {
        String email = newEmail();
        assertEquals(201, register(email, Roles.VENDOR).statusCode());
        UUID ownerId = users.findByEmailIgnoreCase(email).orElseThrow().getId();
        var shop = vendors.findByOwner_Id(ownerId).orElseThrow();

        assertEquals(401, request("GET", "/api/admin/vendors", null, null).statusCode());
        for (Roles role : List.of(Roles.CUSTOMER, Roles.VENDOR, Roles.STAFF)) {
            AppUser caller = saveUser(role, true);
            assertEquals(403, request("GET", "/api/admin/vendors", null, basic(caller.getEmail(), PASSWORD)).statusCode(),
                    role.name());
        }

        var response = request("GET", "/api/admin/vendors", null, basic(ADMIN_EMAIL, PASSWORD));
        assertEquals(200, response.statusCode());
        List<String> ids = JsonPath.parse(response.body()).read("$[*].id", List.class);
        assertTrue(ids.contains(shop.getId().toString()));
    }

    @Test
    void vendorCanReadOnlyTheirOwnShop() throws Exception {
        String email = newEmail();
        assertEquals(201, register(email, Roles.VENDOR).statusCode());
        UUID ownerId = users.findByEmailIgnoreCase(email).orElseThrow().getId();
        var shop = vendors.findByOwner_Id(ownerId).orElseThrow();

        assertEquals(401, request("GET", "/api/vendors/me", null, null).statusCode());
        for (Roles role : List.of(Roles.CUSTOMER, Roles.STAFF)) {
            AppUser caller = saveUser(role, true);
            assertEquals(403, request("GET", "/api/vendors/me", null, basic(caller.getEmail(), PASSWORD)).statusCode(),
                    role.name());
        }
        assertEquals(403, request("GET", "/api/vendors/me", null, basic(ADMIN_EMAIL, PASSWORD)).statusCode());

        var response = request("GET", "/api/vendors/me", null, basic(email, PASSWORD));
        assertEquals(200, response.statusCode());
        var json = JsonPath.parse(response.body());
        assertEquals(shop.getId().toString(), json.read("$.id", String.class));
        assertEquals("Test Shop", json.read("$.shopName", String.class));
        assertEquals("PENDING", json.read("$.status", String.class));
        assertEquals(ownerId.toString(), json.read("$.ownerId", String.class));

        AppUser shopless = saveUser(Roles.VENDOR, true);
        assertEquals(404, request("GET", "/api/vendors/me", null, basic(shopless.getEmail(), PASSWORD)).statusCode());
    }

    private void assertNonAdminsForbidden(String path, String body) throws Exception {
        for (Roles role : List.of(Roles.CUSTOMER, Roles.VENDOR, Roles.STAFF)) {
            AppUser caller = saveUser(role, true);
            assertEquals(403, request("PATCH", path, body, basic(caller.getEmail(), PASSWORD)).statusCode(),
                    role.name());
        }
    }

    private void assertProfile(HttpResponse<String> response, String email, Roles role) {
        Map<?, ?> profile = JsonPath.parse(response.body()).read("$", Map.class);
        assertEquals(email, profile.get("email"));
        assertEquals(role.name(), profile.get("role"));
        assertFalse(profile.containsKey("password"));
        assertFalse(profile.containsKey("passwordHash"));
    }

    private AppUser saveUser(Roles role, boolean enabled) {
        return users.save(new AppUser(newEmail(), encoder.encode(PASSWORD), role, enabled));
    }

    private HttpResponse<String> register(String email, Roles role) throws Exception {
        String body = """
                {"fullName":"Security Test","email":"%s","password":"%s","role":"%s","shopName":"Test Shop"}
                """.formatted(email, PASSWORD, role);
        return request("POST", "/api/auth/register", body, null);
    }

    private HttpResponse<String> request(String method, String path, String body, String authorization)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (authorization != null) {
            builder.header("Authorization", authorization);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        return client.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String basic(String email, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((email + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    private static String newEmail() {
        return UUID.randomUUID() + "@example.test";
    }
}
