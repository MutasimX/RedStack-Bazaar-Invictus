package com.RedStack.Bazaar.config;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:bazaar_storefront_tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "springdoc.api-docs.path=/v3/api-docs",
        "springdoc.swagger-ui.path=/docs",
        "app.admin.email=storefront-test-admin@example.test",
        "app.admin.password=storefront-test-only",
        "app.demo.enabled=false"
})
class StorefrontIntegrationTest {

    @LocalServerPort int port;

    private final HttpClient http = HttpClient.newHttpClient();   // does not follow redirects

    private HttpResponse<String> get(String path, String... headers) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET();
        if (headers.length > 0) builder.headers(headers);
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String basic(String user, String password) {
        return "Basic " + Base64.getEncoder()
                .encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void storefrontFilesArePublic() throws Exception {
        var page = get("/shop/index.html");
        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("RedStack Bazaar"));

        assertEquals(200, get("/shop/app.js").statusCode());
        assertEquals(200, get("/shop/styles.css").statusCode());
    }

    @Test
    void shopRootRedirectsToIndex() throws Exception {
        var response = get("/shop");
        assertTrue(response.statusCode() >= 300 && response.statusCode() < 400);
        assertTrue(response.headers().firstValue("Location").orElse("").endsWith("/shop/index.html"));
    }

    @Test
    void protectedApiStillRequiresLoginAndKeepsChallengeForNormalClients() throws Exception {
        var response = get("/api/orders");
        assertEquals(401, response.statusCode());
        assertTrue(response.headers().firstValue("WWW-Authenticate").isPresent());
    }

    @Test
    void browserRequestsGetJson401WithoutBasicPopup() throws Exception {
        var response = get("/api/me",
                "Authorization", basic("nobody@example.test", "wrong-password"),
                "X-Requested-With", "XMLHttpRequest");

        assertEquals(401, response.statusCode());
        assertTrue(response.headers().firstValue("WWW-Authenticate").isEmpty());
        assertEquals(401, (int) JsonPath.read(response.body(), "$.status"));
    }
}