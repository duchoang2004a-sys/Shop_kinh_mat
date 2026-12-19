package com.eyestore;

import com.eyestore.domain.rules.QrCodeEncoder;
import com.eyestore.domain.rules.VietQrUtils;
import org.junit.Test;

import static org.junit.Assert.*;

public class VietQrUtilsTest {

    @Test
    public void verifiesEmvCoCrc16AndExactVndAmountTag() {
        String bodyWithoutCrc = "00020101021238570010A00000072701270006970436011301234567890120208QRIBFTTA5303704540712500005802VN62160812EYEORD0001016304";
        String crc = VietQrUtils.crc16Ccitt(bodyWithoutCrc);
        String fullPayload = bodyWithoutCrc + crc;

        assertEquals(4, crc.length());
        assertTrue(VietQrUtils.isValidEmvCoVietQr(fullPayload));
        assertTrue(VietQrUtils.containsAmountVnd(fullPayload, 1250000L));
        assertFalse(VietQrUtils.containsAmountVnd(fullPayload, 500000L));

        // Tampering payload must invalidate CRC
        String tampered = fullPayload.replace("1250000", "1250001");
        assertFalse(VietQrUtils.isValidEmvCoVietQr(tampered));
    }

    @Test
    public void encodesValidIso18004QrMatrixForEmvCoVietQrPayload() {
        String bodyWithoutCrc = "00020101021238570010A00000072701270006970436011301234567890120208QRIBFTTA5303704540712500005802VN62160812EYEORD0001016304";
        String fullPayload = bodyWithoutCrc + VietQrUtils.crc16Ccitt(bodyWithoutCrc);

        boolean[][] matrix = QrCodeEncoder.encodeByteModeM(fullPayload);
        int size = matrix.length;
        assertTrue(size >= 21 && size <= 81);
        assertEquals(size, matrix[0].length);

        // Verify top-left, top-right, bottom-left 7x7 finder cores & dark module
        assertTrue(matrix[3][3]);
        assertTrue(matrix[3][size - 4]);
        assertTrue(matrix[size - 4][3]);
        assertTrue(matrix[size - 8][8]);
        assertFalse(matrix[7][7]);
    }
}
