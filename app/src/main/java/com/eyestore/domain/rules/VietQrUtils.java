package com.eyestore.domain.rules;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

public final class VietQrUtils {
    private VietQrUtils() {}

    public static String crc16Ccitt(String input) {
        int crc = 0xFFFF;
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            crc ^= ((b & 0xFF) << 8);
            for (int i = 0; i < 8; i++) {
                if ((crc & 0x8000) != 0) {
                    crc = (crc << 1) ^ 0x1021;
                } else {
                    crc <<= 1;
                }
                crc &= 0xFFFF;
            }
        }
        return String.format(Locale.ROOT, "%04X", crc & 0xFFFF);
    }

    public static boolean isValidEmvCoVietQr(String qrPayload) {
        if (qrPayload == null || qrPayload.length() < 16) return false;
        if (!qrPayload.startsWith("000201")) return false;
        int idx = qrPayload.length() - 8;
        if (!"6304".equals(qrPayload.substring(idx, idx + 4))) return false;
        String expected = crc16Ccitt(qrPayload.substring(0, idx + 4));
        return expected.equalsIgnoreCase(qrPayload.substring(idx + 4));
    }

    public static boolean containsAmountVnd(String qrPayload, long expectedVnd) {
        if (qrPayload == null || expectedVnd <= 0) return false;
        String amountStr = String.valueOf(expectedVnd);
        String tag54 = "54" + String.format(Locale.ROOT, "%02d", amountStr.length()) + amountStr;
        return qrPayload.contains(tag54);
    }
}
