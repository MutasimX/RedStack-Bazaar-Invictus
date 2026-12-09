package com.RedStack.Bazaar.exceptions;

import com.RedStack.Bazaar.enums.Roles;
import com.RedStack.Bazaar.models.AppUser;
import com.RedStack.Bazaar.repositories.AppUserRepository;
import com.RedStack.Bazaar.services.OrderService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:bazaar_error_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "springdoc.api-docs.path=/v3/api-docs",
        "springdoc.swagger-ui.path=/docs",
        "app.admin.email=error-test-admin@example.test",
        "app.admin.password=error-test-only"
})
class ApiErrorIntegrationTest {

    private static final String ADMIN = "error-test-admin@example.test";
    private static final String PASSWORD = "error-test-only";
    private static final String PRIVATE_DETAIL = "private test detail";
    private static final Set<String> FIELDS = Set.of("timestamp", "status", "error", "message", "path");

    @LocalServerPort int port;
    @Autowired AppUserRepository users;
    @Autowired PasswordEncoder encoder;
    @MockitoSpyBean OrderService orders;

    private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();

    @Test
    void invalidRequestsReturnSafeBadRequestJson() throws Exception {
        String registration = "/api/auth/register";
        assertError(request("POST", registration, "{}", null), 400, "Bad Request",
                registration, "Request validation failed.");
        assertError(request("POST", registration, "{\"password\": \"" + PRIVATE_DETAIL, null), 400, "Bad Request",
                registration, "Request body is missing or malformed.");
        assertError(request("GET", "/api/products/not-a-uuid", null, null), 400, "Bad Request",
                "/api/products/not-a-uuid", "The request could not be processed.");
    }

    @Test
    void missingOrInvalidCredentialsReturnJsonAndBasicChallenge() throws Exception {
        var missing = request("GET", "/api/me?irrelevant=true", null, null);
        var invalid = request("GET", "/api/me", null, basic(ADMIN, PRIVATE_DETAIL));
        for (var response : java.util.List.of(missing, invalid)) {
            assertError(response, 401, "Unauthorized", "/api/me", "Valid HTTP Basic credentials are required.");
            assertEquals("Basic realm=\"Realm\"", response.headers().firstValue("WWW-Authenticate").orElseThrow());
        }
    }

    @Test
    void wrongRoleReturnsForbiddenJson() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        var customer = users.save(new AppUser(email, encoder.encode(PASSWORD), Roles.CUSTOMER, true));
        String path = "/api/admin/users/" + customer.getId() + "/role";
        assertError(request("PATCH", path, "{\"role\":\"STAFF\"}", basic(email, PASSWORD)),
                403, "Forbidden", path, "Access denied.");
    }

    @Test
    void missingResourcesReturnNotFoundJson() throws Exception {
        String id = UUID.randomUUID().toString();
        String path = "/api/products/" + id;
        assertError(request("GET", path, null, null), 404, "Not Found", path, "Product not found: " + id);
        assertError(request("GET", "/no-such-route", null, basic(ADMIN, PASSWORD)), 404, "Not Found",
                "/no-such-route", "The request could not be processed.");
    }

    @Test
    void optimisticStockConflictKeepsStatusAndSafeMessage() throws Exception {
        UUID id = UUID.randomUUID();
        String path = "/api/orders/" + id;
        doThrow(new OptimisticLockingFailureException(PRIVATE_DETAIL)).when(orders).getOrder(id, ADMIN);
        assertError(request("GET", path, null, basic(ADMIN, PASSWORD)), 409, "Conflict",
                path, "Stock changed during this request. Try again.");
    }

    @Test
    void unexpectedFailureReturnsSafeServerErrorJson() throws Exception {
        UUID id = UUID.randomUUID();
        String path = "/api/orders/" + id;
        doThrow(new IllegalStateException(PRIVATE_DETAIL)).when(orders).getOrder(id, ADMIN);
        assertError(request("GET", path, null, basic(ADMIN, PASSWORD)), 500, "Internal Server Error",
                path, "An unexpected error occurred.");
    }

    @Test
    void swaggerIsPublicAndDocumentsBasicAuth() throws Exception {
        assertEquals(200, request("GET", "/docs", null, null).statusCode());
        var spec = request("GET", "/v3/api-docs", null, null);
        assertEquals(200, spec.statusCode());
        var json = JsonPath.parse(spec.body());
        assertEquals("http", json.read("$.components.securitySchemes.basicAuth.type", String.class));
        assertEquals("basic", json.read("$.components.securitySchemes.basicAuth.scheme", String.class));
        assertNotNull(json.read("$.security[0].basicAuth"));
        assertNotNull(json.read("$.paths['/api/me'].get"));
        var me = request("GET", "/api/me", null, basic(ADMIN, PASSWORD));
        assertEquals(200, me.statusCode());
        assertEquals("ADMIN", JsonPath.parse(me.body()).read("$.role", String.class));
    }

    private static void assertError(HttpResponse<String> response, int status, String error, String path,
                                    String message) {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        Map<?, ?> body = JsonPath.parse(response.body()).read("$", Map.class);
        assertEquals(FIELDS, body.keySet());
        assertEquals(status, body.get("status"));
        assertEquals(error, body.get("error"));
        assertEquals(path, body.get("path"));
        assertEquals(message, body.get("message"));
        assertDoesNotThrow(() -> Instant.parse((String) body.get("timestamp")));
        assertFalse(response.body().contains(PRIVATE_DETAIL));
    }

    private HttpResponse<String> request(String method, String path, String body, String credentials)
            throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (credentials != null) {
            builder.header("Authorization", credentials);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
        }
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body);
        return http.send(builder.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String basic(String email, String password) {
        return "Basic " + Base64.getEncoder().encodeToString((email + ":" + password).getBytes(StandardCharsets.UTF_8));
    }
}
