package com.RedStack.Bazaar;

import com.RedStack.Bazaar.model.AppUser;
import com.RedStack.Bazaar.model.Role;
import com.RedStack.Bazaar.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:bazaar-security",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "springdoc.swagger-ui.path=/docs",
        "springdoc.api-docs.path=/v3/api-docs",
        "ADMIN_EMAIL=",
        "ADMIN_PASSWORD="
})
@Import(BazaarApplicationTests.SecurityProbeController.class)
class BazaarApplicationTests {

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder encoder;

    @Test
    void docsAndPublicApiRoutesAllowAnonymousRequests() throws Exception {
        assertEquals(302, status("GET", "/docs", null));
        assertEquals(200, status("GET", "/v3/api-docs", null));
        assertEquals(200, status("GET", "/v3/api-docs.yaml", null));
        assertEquals(200, status("GET", "/api/scanner/decode", null));
        assertEquals(200, status("POST", "/api/auth/register", null));
        assertEquals(200, status("GET", "/api/products", null));
        assertEquals(200, status("GET", "/api/products/sample", null));
        assertEquals(401, status("POST", "/api/products", null));
    }

    @Test
    void storedAccountsControlBasicAuthenticationAndAdminAccess() throws Exception {
        String admin = account(Role.ADMIN, true);
        String customer = account(Role.CUSTOMER, true);
        String disabled = account(Role.ADMIN, false);

        assertEquals(401, status("GET", "/api/admin/security-check", null));
        assertEquals(200, status("GET", "/api/admin/security-check", admin));
        assertEquals(200, status("POST", "/api/admin/security-check", admin));
        assertEquals(403, status("GET", "/api/admin/security-check", customer));
        assertEquals(401, status("GET", "/api/admin/security-check", disabled));
        assertEquals(401, status("GET", "/api/admin/security-check", admin.split(":", 2)[0] + ":" + UUID.randomUUID()));
        assertEquals(401, status("GET", "/api/admin/security-check", UUID.randomUUID() + ":" + UUID.randomUUID()));
    }

    private String account(Role role, boolean enabled) {
        String email = UUID.randomUUID() + "@example.test";
        String password = UUID.randomUUID().toString();
        users.save(new AppUser(email, encoder.encode(password), role, enabled));
        return email + ":" + password;
    }

    private int status(String method, String path, String credential) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (credential != null) {
            request.header("Authorization", "Basic " + Base64.getEncoder()
                    .encodeToString(credential.getBytes(StandardCharsets.UTF_8)));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    @RestController
    static class SecurityProbeController {

        @GetMapping({"/api/scanner/decode", "/api/products", "/api/products/sample"})
        public String publicRead() {
            return "OK";
        }

        @PostMapping("/api/auth/register")
        public String publicRegister() {
            return "OK";
        }

        @GetMapping("/api/admin/security-check")
        @PreAuthorize("hasRole('ADMIN')")
        public String adminRead() {
            return "OK";
        }

        @PostMapping("/api/admin/security-check")
        @PreAuthorize("hasRole('ADMIN')")
        public String adminWrite() {
            return "OK";
        }
    }
}
