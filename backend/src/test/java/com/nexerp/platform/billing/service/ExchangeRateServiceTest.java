package com.nexerp.platform.billing.service;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class ExchangeRateServiceTest {

    private final ExchangeRateService service = new ExchangeRateService(
        "https://api.frankfurter.dev/v2/rates?base=USD&quotes=INR,EUR,GBP",
        new ObjectMapper()
    );

    @Test
    void parseResponse_supportsFrankfurterV2ArrayFormat() {
        String json = """
            [
              {"date":"2026-12-30","base":"USD","quote":"INR","rate":86.42},
              {"date":"2026-12-30","base":"USD","quote":"EUR","rate":0.91},
              {"date":"2026-12-30","base":"USD","quote":"GBP","rate":0.78}
            ]
            """;

        var snapshot = service.parseResponse(json, Instant.now());

        assertNotNull(snapshot);
        assertEquals("frankfurter", snapshot.source());
        assertEquals("2026-12-30", snapshot.asOfDate());
        assertEquals(0, new BigDecimal("86.42").compareTo(snapshot.rates().get("INR")));
        assertEquals(0, new BigDecimal("0.91").compareTo(snapshot.rates().get("EUR")));
        assertEquals(0, new BigDecimal("0.78").compareTo(snapshot.rates().get("GBP")));
    }

    @Test
    void parseResponse_supportsLegacyV1ObjectFormat() {
        String json = """
            {
              "base": "USD",
              "date": "2026-12-29",
              "rates": { "INR": 85.95, "EUR": 0.93, "GBP": 0.80 }
            }
            """;

        var snapshot = service.parseResponse(json, Instant.now());

        assertNotNull(snapshot);
        assertEquals("frankfurter", snapshot.source());
        assertEquals("2026-12-29", snapshot.asOfDate());
        assertEquals(0, new BigDecimal("85.95").compareTo(snapshot.rates().get("INR")));
    }

    @Test
    void parseResponse_returnsNullOnInvalidJson() {
        assertNull(service.parseResponse("not json", Instant.now()));
        assertNull(service.parseResponse("[]", Instant.now()));
    }
}
