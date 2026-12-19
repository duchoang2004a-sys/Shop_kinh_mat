package com.eyestore.payment;

import com.eyestore.order.Order;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class VietQrService {

    /**
     * Generates an EMVCo / NAPAS 24/7 VietQR compliant payload string.
     * Pre-fills beneficiary BIN, account number, integer VND amount (tag 54),
     * and unique order transfer reference (tag 62.08), terminated with CRC16-CCITT (tag 63).
     */
    public String buildEmvCoVietQrPayload(
            String bankBin,
            String accountNumber,
            BigDecimal amountVnd,
            String transferReference
    ) {
        String cleanBin = bankBin != null ? bankBin.replaceAll("[^0-9]", "") : "970436";
        String cleanAccount = accountNumber != null ? accountNumber.replaceAll("[^A-Za-z0-9]", "") : "";
        long vndInteger = amountVnd != null ? amountVnd.setScale(0, RoundingMode.HALF_UP).longValue() : 0L;
        String safeRef = sanitizeAscii(transferReference, 25);

        String beneficiaryOrg = tlv("00", cleanBin) + tlv("01", cleanAccount);
        String merchantAccountInfo = tlv("00", "A000000727")
                + tlv("01", beneficiaryOrg)
                + tlv("02", "QRIBFTTA");
        String additionalData = tlv("08", safeRef);

        StringBuilder raw = new StringBuilder();
        raw.append(tlv("00", "01")); // Payload Format Indicator
        raw.append(tlv("01", "12")); // Dynamic QR
        raw.append(tlv("38", merchantAccountInfo)); // NAPAS 24/7 Account Transfer
        raw.append(tlv("53", "704")); // VND ISO 4217
        if (vndInteger > 0) {
            raw.append(tlv("54", String.valueOf(vndInteger)));
        }
        raw.append(tlv("58", "VN"));
        raw.append(tlv("62", additionalData));
        raw.append("6304");

        String crc = crc16Ccitt(raw.toString());
        return raw.append(crc).toString();
    }

    public String buildTransferReference(Order order, int attemptSequence) {
        String code = order.getOrderCode() != null ? order.getOrderCode().replace("-", "") : order.getId();
        String base = sanitizeAscii(code, 18);
        if (attemptSequence <= 1) {
            return base;
        }
        return sanitizeAscii(base + "R" + attemptSequence, 25);
    }

    public static String tlv(String tag, String value) {
        String v = value != null ? value : "";
        return tag + String.format(Locale.ROOT, "%02d", v.length()) + v;
    }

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

    public static boolean verifyCrc16(String qrPayload) {
        if (qrPayload == null || qrPayload.length() < 8) return false;
        int crcTagIdx = qrPayload.length() - 8;
        if (!"6304".equals(qrPayload.substring(crcTagIdx, crcTagIdx + 4))) return false;
        String expected = crc16Ccitt(qrPayload.substring(0, crcTagIdx + 4));
        return expected.equalsIgnoreCase(qrPayload.substring(crcTagIdx + 4));
    }

    private static String sanitizeAscii(String raw, int maxLen) {
        if (raw == null) return "EYESTORE";
        String clean = raw.replaceAll("[^A-Za-z0-9\\s]", "").trim().replaceAll("\\s+", "");
        if (clean.isEmpty()) clean = "EYESTORE";
        return clean.length() > maxLen ? clean.substring(0, maxLen) : clean;
    }
}
