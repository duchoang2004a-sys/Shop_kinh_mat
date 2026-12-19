package com.eyestore.core.utils;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

public final class CurrencyUtils {
    private static final Locale VI_LOCALE = new Locale("vi", "VN");

    private CurrencyUtils() {}

    public static String formatVnd(BigDecimal amount) {
        if (amount == null) return "0 đ";
        NumberFormat nf = NumberFormat.getNumberInstance(VI_LOCALE);
        nf.setMaximumFractionDigits(0);
        return nf.format(amount) + " đ";
    }
}
