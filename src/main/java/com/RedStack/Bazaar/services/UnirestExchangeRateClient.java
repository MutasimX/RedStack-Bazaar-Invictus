package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.exceptions.ExchangeRateUnavailableException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.annotation.PreDestroy;
import kong.unirest.core.HttpResponse;
import kong.unirest.core.Unirest;
import kong.unirest.core.UnirestInstance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Map;
import java.util.regex.Pattern;


@Component
public class UnirestExchangeRateClient implements ExchangeRateClient {

    private static final String BASE_CURRENCY = "OMR";
    private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Z]{3}");

    private final UnirestInstance http;
    private final JsonMapper json;
    private final String baseUrl;

    public UnirestExchangeRateClient(
            @Value("${app.exchange-rate.base-url}") String baseUrl,
            @Value("${app.exchange-rate.connect-timeout-ms}") int connectTimeoutMs,
            @Value("${app.exchange-rate.request-timeout-ms}") int requestTimeoutMs,
            JsonMapper json) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.json = json;

        this.http = Unirest.spawnInstance();
        this.http.config()
                .connectTimeout(connectTimeoutMs)
                .requestTimeout(requestTimeoutMs);
    }

    @Override
    public BigDecimal rateFromOmr(String currency) {
        if (currency == null || !CURRENCY_CODE.matcher(currency).matches()) {
            throw new IllegalArgumentException("Currency must be a 3-letter upper-case code");
        }

        HttpResponse<String> response;
        try {
            response = http.get(baseUrl + "/" + BASE_CURRENCY).asString();
        } catch (RuntimeException ex) {
            throw new ExchangeRateUnavailableException("Rate provider unreachable: " + ex.getMessage(), ex);
        }

        if (!response.isSuccess()) {
            throw new ExchangeRateUnavailableException("Rate provider returned HTTP " + response.getStatus());
        }

        RatesPayload payload;
        try {
            payload = json.readValue(response.getBody(), RatesPayload.class);
        } catch (RuntimeException ex) {
            throw new ExchangeRateUnavailableException("Rate provider sent malformed data", ex);
        }

        if (payload == null
                || !"success".equals(payload.result())
                || !BASE_CURRENCY.equals(payload.baseCode())
                || payload.rates() == null) {
            throw new ExchangeRateUnavailableException("Rate provider sent an unexpected payload");
        }

        BigDecimal rate = payload.rates().get(currency);
        if (rate == null) {
            throw new ExchangeRateUnavailableException("No rate for " + currency);
        }
        if (rate.signum() <= 0) {
            throw new ExchangeRateUnavailableException("Invalid rate " + rate + " for " + currency);
        }
        return rate;
    }

    @PreDestroy
    void close() {
        http.close();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RatesPayload(
            String result,
            @JsonProperty("base_code") String baseCode,
            Map<String, BigDecimal> rates) {
    }
}