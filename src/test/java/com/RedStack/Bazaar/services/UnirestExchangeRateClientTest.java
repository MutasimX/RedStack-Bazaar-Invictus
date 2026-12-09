package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.exceptions.ExchangeRateUnavailableException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class UnirestExchangeRateClientTest {

    private static final String OK_BODY =
            "{\"result\":\"success\",\"base_code\":\"OMR\",\"rates\":{\"OMR\":1,\"USD\":2.6008,\"EUR\":2.4}}";

    private HttpServer server;
    private ExecutorService executor;
    private UnirestExchangeRateClient client;

    private volatile int status = 200;
    private volatile String body = OK_BODY;
    private volatile long delayMs = 0;
    private volatile String lastPath;

    @BeforeEach
    void startFakeProvider() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/latest", exchange -> {
            lastPath = exchange.getRequestURI().getPath();
            try {
                if (delayMs > 0) Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        executor = Executors.newCachedThreadPool();
        server.setExecutor(executor);
        server.start();
        client = newClient("http://127.0.0.1:" + server.getAddress().getPort() + "/latest");
    }

    @AfterEach
    void stop() {
        client.close();
        server.stop(0);
        executor.shutdownNow();
    }

    private static UnirestExchangeRateClient newClient(String url) {
        return new UnirestExchangeRateClient(url, 500, 500, JsonMapper.builder().build());
    }

    @Test
    void returnsOmrBasedRate() {
        assertEquals(new BigDecimal("2.6008"), client.rateFromOmr("USD"));
        assertEquals("/latest/OMR", lastPath);
    }

    @Test
    void http500_isUnavailable() {
        status = 500;
        body = "{\"error\":\"boom\"}";
        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("USD"));
    }

    @Test
    void malformedJson_isUnavailable() {
        body = "not json at all";
        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("USD"));
    }

    @Test
    void providerErrorResult_isUnavailable() {
        body = "{\"result\":\"error\",\"error-type\":\"unsupported-code\"}";
        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("USD"));
    }

    @Test
    void wrongBaseCurrency_isUnavailable() {
        body = "{\"result\":\"success\",\"base_code\":\"USD\",\"rates\":{\"USD\":1}}";
        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("USD"));
    }

    @Test
    void missingRate_isUnavailable() {
        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("XYZ"));
    }

    @Test
    void zeroOrNegativeRate_isUnavailable() {
        body = "{\"result\":\"success\",\"base_code\":\"OMR\",\"rates\":{\"USD\":0,\"EUR\":-1}}";
        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("USD"));
        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("EUR"));
    }

    @Test
    void nonNumericRate_isUnavailable() {
        body = "{\"result\":\"success\",\"base_code\":\"OMR\",\"rates\":{\"USD\":\"abc\"}}";
        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("USD"));
    }

    @Test
    void slowProvider_timesOut() {
        delayMs = 3000;
        long start = System.nanoTime();

        assertThrows(ExchangeRateUnavailableException.class, () -> client.rateFromOmr("USD"));

        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertTrue(elapsedMs < 2500, "should give up near the 500 ms timeout, took " + elapsedMs);
    }

    @Test
    void unreachableProvider_isUnavailable() {
        UnirestExchangeRateClient dead = newClient("http://127.0.0.1:1/latest");
        try {
            assertThrows(ExchangeRateUnavailableException.class, () -> dead.rateFromOmr("USD"));
        } finally {
            dead.close();
        }
    }
}