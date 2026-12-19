package com.eyestore;

import com.eyestore.core.utils.CurrencyUtils;
import org.junit.Test;
import java.math.BigDecimal;
import static org.junit.Assert.*;

public class CurrencyUtilsTest {
    @Test
    public void formatVndHandlesBigDecimalCleanly() {
        String formatted = CurrencyUtils.formatVnd(new BigDecimal("1250000"));
        assertTrue(formatted.endsWith("đ"));
        assertTrue(formatted.contains("1"));
        assertTrue(formatted.contains("250"));
    }

    @Test
    public void formatVndNullReturnsZero() {
        assertEquals("0 đ", CurrencyUtils.formatVnd(null));
    }
}
