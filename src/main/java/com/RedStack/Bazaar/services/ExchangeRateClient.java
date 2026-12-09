package com.RedStack.Bazaar.services;

import com.RedStack.Bazaar.exceptions.ExchangeRateUnavailableException;

import java.math.BigDecimal;

public interface ExchangeRateClient {

    /**
     * How many units of {@code currency} one OMR buys (e.g. USD -> 2.6008).
     *
     * @param currency 3-letter upper-case code, already validated by the caller
     * @throws ExchangeRateUnavailableException if no usable rate can be obtained
     */
    BigDecimal rateFromOmr(String currency);
}