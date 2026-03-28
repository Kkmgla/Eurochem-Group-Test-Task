package com.eurochem.testtask.service.invoice;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StageInvoiceGenerationServiceTest {

    @Test
    void splitAmount_100_into3() {
        List<BigDecimal> parts = StageInvoiceGenerationService.splitAmount(new BigDecimal("100.00"), 3);
        assertEquals(3, parts.size());
        assertEquals(new BigDecimal("33.34"), parts.get(0));
        assertEquals(new BigDecimal("33.33"), parts.get(1));
        assertEquals(new BigDecimal("33.33"), parts.get(2));
        BigDecimal sum = parts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, sum.compareTo(new BigDecimal("100.00")));
    }

    @Test
    void splitAmount_5000_into2() {
        List<BigDecimal> parts = StageInvoiceGenerationService.splitAmount(new BigDecimal("5000.00"), 2);
        assertEquals(2, parts.size());
        assertEquals(new BigDecimal("2500.00"), parts.get(0));
        assertEquals(new BigDecimal("2500.00"), parts.get(1));
    }
}
