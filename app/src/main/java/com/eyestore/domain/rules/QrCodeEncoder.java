package com.eyestore.domain.rules;

import java.nio.charset.StandardCharsets;

/**
 * Pure Java ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level M, Versions 1..16).
 * Generates standard QR bit matrices locally with zero external dependencies or network calls.
 */
public final class QrCodeEncoder {

    private static final int[][] ALIGNMENT_POSITIONS = {
            {}, // dummy 0
            {}, // V1
            {6, 18},
            {6, 22},
            {6, 26},
            {6, 30},
            {6, 34},
            {6, 22, 38},
            {6, 24, 42},
            {6, 26, 46},
            {6, 28, 50},
            {6, 30, 54},
            {6, 32, 58},
            {6, 34, 62},
            {6, 26, 46, 66},
            {6, 26, 48, 70},
            {6, 26, 50, 74}
    };

    // ISO/IEC 18004 Table 9 for ECC Level M: {ecPerBlock, g1Blocks, g1DataCw, g2Blocks, g2DataCw}
    private static final int[][] ECC_LEVEL_M = {
            {0, 0, 0, 0, 0}, // dummy 0
            {10, 1, 16, 0, 0},   // V1  (21x21)
            {16, 1, 28, 0, 0},   // V2  (25x25)
            {26, 1, 44, 0, 0},   // V3  (29x29)
            {18, 2, 32, 0, 0},   // V4  (33x33)
            {24, 2, 43, 0, 0},   // V5  (37x37)
            {16, 4, 27, 0, 0},   // V6  (41x41)
            {18, 4, 31, 0, 0},   // V7  (45x45)
            {22, 2, 38, 2, 39},  // V8  (49x49)
            {22, 3, 36, 2, 37},  // V9  (53x53)
            {26, 4, 43, 1, 44},  // V10 (57x57)
            {30, 1, 50, 4, 51},  // V11 (61x61)
            {22, 6, 36, 2, 37},  // V12 (65x65)
            {22, 8, 37, 1, 38},  // V13 (69x69)
            {24, 4, 40, 5, 41},  // V14 (73x73)
            {24, 5, 41, 5, 42},  // V15 (77x77)
            {28, 7, 45, 3, 46}   // V16 (81x81)
    };

    private QrCodeEncoder() {}

    public static boolean[][] encodeByteModeM(String content) {
        if (content == null || content.isEmpty()) {
            throw new IllegalArgumentException("Nội dung QR không được trống.");
        }
        byte[] payload = content.getBytes(StandardCharsets.UTF_8);

        int version = -1;
        for (int v = 1; v < ECC_LEVEL_M.length; v++) {
            int[] spec = ECC_LEVEL_M[v];
            int totalDataCw = spec[1] * spec[2] + spec[3] * spec[4];
            int headerBits = 4 + (v <= 9 ? 8 : 16);
            if (headerBits + payload.length * 8 <= totalDataCw * 8) {
                version = v;
                break;
            }
        }
        if (version == -1) {
            throw new IllegalArgumentException("Payload QR vượt quá dung lượng hỗ trợ (" + payload.length + " bytes).");
        }

        int[] spec = ECC_LEVEL_M[version];
        int ecPerBlk = spec[0];
        int b1 = spec[1];
        int d1 = spec[2];
        int b2 = spec[3];
        int d2 = spec[4];
        int totalDataCw = b1 * d1 + b2 * d2;

        byte[] dataCodewords = buildDataCodewords(payload, version, totalDataCw);
        byte[] interleaved = addReedSolomonAndInterleave(dataCodewords, ecPerBlk, b1, d1, b2, d2);

        int size = 4 * version + 17;
        boolean[][] isFunction = new boolean[size][size];
        boolean[][] baseModules = new boolean[size][size];

        drawFunctionPatterns(version, size, baseModules, isFunction);
        placeCodewords(size, interleaved, baseModules, isFunction);

        int bestMask = 0;
        int minPenalty = Integer.MAX_VALUE;
        boolean[][] bestGrid = null;

        for (int mask = 0; mask < 8; mask++) {
            boolean[][] candidate = copyGrid(baseModules);
            applyMask(size, mask, candidate, isFunction);
            drawFormatBits(size, mask, candidate);
            if (version >= 7) {
                drawVersionBits(version, size, candidate);
            }
            int penalty = computePenaltyScore(size, candidate);
            if (penalty < minPenalty) {
                minPenalty = penalty;
                bestMask = mask;
                bestGrid = candidate;
            }
        }

        if (bestGrid == null) {
            bestGrid = baseModules;
            applyMask(size, bestMask, bestGrid, isFunction);
            drawFormatBits(size, bestMask, bestGrid);
        }
        return bestGrid;
    }

    private static byte[] buildDataCodewords(byte[] payload, int version, int totalDataCw) {
        int totalBits = totalDataCw * 8;
        int[] bitBuf = new int[totalBits];
        int bitPos = 0;

        // Mode indicator: 0100 (Byte mode)
        bitPos = appendBits(bitBuf, bitPos, 0b0100, 4);
        // Character count indicator
        bitPos = appendBits(bitBuf, bitPos, payload.length, version <= 9 ? 8 : 16);
        for (byte b : payload) {
            bitPos = appendBits(bitBuf, bitPos, b & 0xFF, 8);
        }
        // Terminator up to 4 bits
        int termLen = Math.min(4, totalBits - bitPos);
        bitPos += termLen;
        // Pad to byte boundary
        while (bitPos % 8 != 0) {
            bitPos++;
        }

        byte[] out = new byte[totalDataCw];
        int cwIdx = bitPos / 8;
        for (int i = 0; i < cwIdx; i++) {
            int val = 0;
            for (int b = 0; b < 8; b++) {
                val = (val << 1) | bitBuf[i * 8 + b];
            }
            out[i] = (byte) val;
        }
        for (int pad = 0; cwIdx < totalDataCw; cwIdx++, pad++) {
            out[cwIdx] = (byte) ((pad % 2 == 0) ? 0xEC : 0x11);
        }
        return out;
    }

    private static int appendBits(int[] buf, int pos, int val, int len) {
        for (int i = len - 1; i >= 0; i--) {
            buf[pos++] = (val >>> i) & 1;
        }
        return pos;
    }

    private static byte[] addReedSolomonAndInterleave(
            byte[] dataCw, int ecLen, int b1, int d1, int b2, int d2
    ) {
        int totalBlocks = b1 + b2;
        byte[][] dataBlocks = new byte[totalBlocks][];
        byte[][] ecBlocks = new byte[totalBlocks][];
        int[] rsGen = reedSolomonDivisor(ecLen);

        int offset = 0;
        for (int i = 0; i < totalBlocks; i++) {
            int len = i < b1 ? d1 : d2;
            byte[] blk = new byte[len];
            System.arraycopy(dataCw, offset, blk, 0, len);
            offset += len;
            dataBlocks[i] = blk;
            ecBlocks[i] = reedSolomonRemainder(blk, rsGen, ecLen);
        }

        byte[] result = new byte[dataCw.length + totalBlocks * ecLen];
        int outIdx = 0;
        int maxDataLen = Math.max(d1, d2);
        for (int col = 0; col < maxDataLen; col++) {
            for (int blk = 0; blk < totalBlocks; blk++) {
                if (col < dataBlocks[blk].length) {
                    result[outIdx++] = dataBlocks[blk][col];
                }
            }
        }
        for (int col = 0; col < ecLen; col++) {
            for (int blk = 0; blk < totalBlocks; blk++) {
                result[outIdx++] = ecBlocks[blk][col];
            }
        }
        return result;
    }

    private static int[] reedSolomonDivisor(int degree) {
        int[] result = new int[degree];
        result[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                result[j] = gfMul(result[j], root);
                if (j + 1 < degree) {
                    result[j] ^= result[j + 1];
                }
            }
            root = gfMul(root, 0x02);
        }
        return result;
    }

    private static byte[] reedSolomonRemainder(byte[] data, int[] divisor, int degree) {
        int[] rem = new int[degree];
        for (byte b : data) {
            int factor = (b & 0xFF) ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, degree - 1);
            rem[degree - 1] = 0;
            for (int i = 0; i < degree; i++) {
                rem[i] ^= gfMul(divisor[i], factor);
            }
        }
        byte[] out = new byte[degree];
        for (int i = 0; i < degree; i++) {
            out[i] = (byte) rem[i];
        }
        return out;
    }

    private static int gfMul(int x, int y) {
        int z = 0;
        for (int i = 7; i >= 0; i--) {
            z = (z << 1) ^ ((z >>> 7) * 0x11D);
            z ^= ((y >>> i) & 1) * x;
        }
        return z;
    }

    private static void drawFunctionPatterns(int version, int size, boolean[][] m, boolean[][] func) {
        // Timing patterns
        for (int i = 0; i < size; i++) {
            boolean dark = (i % 2 == 0);
            setFunction(6, i, dark, m, func);
            setFunction(i, 6, dark, m, func);
        }

        // Finder patterns + white separators
        drawFinder(0, 0, size, m, func);
        drawFinder(0, size - 7, size, m, func);
        drawFinder(size - 7, 0, size, m, func);

        // Alignment patterns
        int[] pos = ALIGNMENT_POSITIONS[version];
        for (int r : pos) {
            for (int c : pos) {
                if ((r == 6 && c == 6) || (r == 6 && c == size - 7) || (r == size - 7 && c == 6)) {
                    continue;
                }
                drawAlignment(r, c, m, func);
            }
        }

        // Reserve format info zones + mandatory dark module
        for (int i = 0; i <= 8; i++) {
            if (i != 6) {
                func[8][i] = true;
                func[i][8] = true;
            }
        }
        for (int i = 0; i < 8; i++) {
            func[8][size - 1 - i] = true;
            func[size - 1 - i][8] = true;
        }
        setFunction(size - 8, 8, true, m, func);

        // Reserve version info zones for V >= 7
        if (version >= 7) {
            for (int i = 0; i < 6; i++) {
                for (int j = 0; j < 3; j++) {
                    func[i][size - 11 + j] = true;
                    func[size - 11 + j][i] = true;
                }
            }
        }
    }

    private static void drawFinder(int top, int left, int size, boolean[][] m, boolean[][] func) {
        for (int dr = -1; dr <= 7; dr++) {
            for (int dc = -1; dc <= 7; dc++) {
                int r = top + dr;
                int c = left + dc;
                if (r < 0 || r >= size || c < 0 || c >= size) continue;
                int dist = Math.max(Math.abs(dr - 3), Math.abs(dc - 3));
                boolean dark = (dist != 2 && dist != 4);
                setFunction(r, c, dark, m, func);
            }
        }
    }

    private static void drawAlignment(int centerR, int centerC, boolean[][] m, boolean[][] func) {
        for (int dr = -2; dr <= 2; dr++) {
            for (int dc = -2; dc <= 2; dc++) {
                boolean dark = Math.max(Math.abs(dr), Math.abs(dc)) != 1;
                setFunction(centerR + dr, centerC + dc, dark, m, func);
            }
        }
    }

    private static void setFunction(int r, int c, boolean dark, boolean[][] m, boolean[][] func) {
        m[r][c] = dark;
        func[r][c] = true;
    }

    private static void placeCodewords(int size, byte[] data, boolean[][] m, boolean[][] func) {
        int bitIdx = 0;
        int totalBits = data.length * 8;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int vert = 0; vert < size; vert++) {
                boolean upward = (((right + 1) & 2) == 0);
                int r = upward ? (size - 1 - vert) : vert;
                for (int j = 0; j < 2; j++) {
                    int c = right - j;
                    if (!func[r][c]) {
                        boolean dark = false;
                        if (bitIdx < totalBits) {
                            dark = (((data[bitIdx >>> 3] & 0xFF) >>> (7 - (bitIdx & 7))) & 1) != 0;
                            bitIdx++;
                        }
                        m[r][c] = dark;
                    }
                }
            }
        }
    }

    private static void applyMask(int size, int mask, boolean[][] m, boolean[][] func) {
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (!func[r][c]) {
                    boolean invert = switch (mask) {
                        case 0 -> (r + c) % 2 == 0;
                        case 1 -> r % 2 == 0;
                        case 2 -> c % 3 == 0;
                        case 3 -> (r + c) % 3 == 0;
                        case 4 -> (r / 2 + c / 3) % 2 == 0;
                        case 5 -> (r * c) % 2 + (r * c) % 3 == 0;
                        case 6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0;
                        case 7 -> ((r + c) % 2 + (r * c) % 3) % 2 == 0;
                        default -> false;
                    };
                    if (invert) {
                        m[r][c] = !m[r][c];
                    }
                }
            }
        }
    }

    private static void drawFormatBits(int size, int mask, boolean[][] m) {
        // ECC Level M = 00
        int data = mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        }
        int bits = ((data << 10) | rem) ^ 0x5412;

        // First copy around top-left finder: bit 14 at (8,0) .. bit 0 at (0,8)
        for (int i = 0; i <= 5; i++) {
            m[8][i] = bitAt(bits, 14 - i);
        }
        m[8][7] = bitAt(bits, 8);
        m[8][8] = bitAt(bits, 7);
        m[7][8] = bitAt(bits, 6);
        for (int i = 0; i <= 5; i++) {
            m[5 - i][8] = bitAt(bits, 5 - i);
        }

        // Second copy: bits 14..8 at (n-1,8)..(n-7,8); bits 7..0 at (8,n-8)..(8,n-1)
        for (int i = 0; i < 7; i++) {
            m[size - 1 - i][8] = bitAt(bits, 14 - i);
        }
        for (int i = 0; i < 8; i++) {
            m[8][size - 8 + i] = bitAt(bits, 7 - i);
        }
    }

    private static void drawVersionBits(int version, int size, boolean[][] m) {
        int rem = version;
        for (int i = 0; i < 12; i++) {
            rem = (rem << 1) ^ ((rem >>> 11) * 0x1F25);
        }
        int bits = (version << 12) | rem;
        for (int i = 0; i < 18; i++) {
            boolean dark = ((bits >>> i) & 1) != 0;
            int a = size - 11 + (i % 3);
            int b = i / 3;
            m[a][b] = dark;
            m[b][a] = dark;
        }
    }

    private static boolean bitAt(int val, int bitIndexFromLsb) {
        return ((val >>> bitIndexFromLsb) & 1) != 0;
    }

    private static int computePenaltyScore(int size, boolean[][] m) {
        int penalty = 0;

        // N1: 5+ adjacent same-color modules in rows and columns
        for (int r = 0; r < size; r++) {
            int runLen = 1;
            for (int c = 1; c < size; c++) {
                if (m[r][c] == m[r][c - 1]) {
                    runLen++;
                    if (runLen == 5) penalty += 3;
                    else if (runLen > 5) penalty += 1;
                } else {
                    runLen = 1;
                }
            }
        }
        for (int c = 0; c < size; c++) {
            int runLen = 1;
            for (int r = 1; r < size; r++) {
                if (m[r][c] == m[r - 1][c]) {
                    runLen++;
                    if (runLen == 5) penalty += 3;
                    else if (runLen > 5) penalty += 1;
                } else {
                    runLen = 1;
                }
            }
        }

        // N2: 2x2 blocks of same color
        for (int r = 0; r < size - 1; r++) {
            for (int c = 0; c < size - 1; c++) {
                boolean color = m[r][c];
                if (color == m[r][c + 1] && color == m[r + 1][c] && color == m[r + 1][c + 1]) {
                    penalty += 3;
                }
            }
        }

        // N3: 1:1:3:1:1 patterns (finder-like) in rows and columns
        for (int r = 0; r < size; r++) {
            for (int c = 0; c <= size - 11; c++) {
                if (matchesFinderPenaltyRow(m, r, c)) penalty += 40;
            }
        }
        for (int c = 0; c < size; c++) {
            for (int r = 0; r <= size - 11; r++) {
                if (matchesFinderPenaltyCol(m, r, c)) penalty += 40;
            }
        }

        // N4: dark module ratio deviation from 50%
        int darkCount = 0;
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (m[r][c]) darkCount++;
            }
        }
        int total = size * size;
        int k = Math.abs(darkCount * 20 - total * 10) / total;
        penalty += k * 10;

        return penalty;
    }

    private static boolean matchesFinderPenaltyRow(boolean[][] m, int r, int c) {
        boolean a = m[r][c] && !m[r][c + 1] && m[r][c + 2] && m[r][c + 3] && m[r][c + 4]
                && !m[r][c + 5] && m[r][c + 6] && !m[r][c + 7] && !m[r][c + 8] && !m[r][c + 9] && !m[r][c + 10];
        boolean b = !m[r][c] && !m[r][c + 1] && !m[r][c + 2] && !m[r][c + 3] && m[r][c + 4]
                && !m[r][c + 5] && m[r][c + 6] && m[r][c + 7] && m[r][c + 8] && !m[r][c + 9] && m[r][c + 10];
        return a || b;
    }

    private static boolean matchesFinderPenaltyCol(boolean[][] m, int r, int c) {
        boolean a = m[r][c] && !m[r + 1][c] && m[r + 2][c] && m[r + 3][c] && m[r + 4][c]
                && !m[r + 5][c] && m[r + 6][c] && !m[r + 7][c] && !m[r + 8][c] && !m[r + 9][c] && !m[r + 10][c];
        boolean b = !m[r][c] && !m[r + 1][c] && !m[r + 2][c] && !m[r + 3][c] && m[r + 4][c]
                && !m[r + 5][c] && m[r + 6][c] && m[r + 7][c] && m[r + 8][c] && !m[r + 9][c] && m[r + 10][c];
        return a || b;
    }

    private static boolean[][] copyGrid(boolean[][] src) {
        boolean[][] dst = new boolean[src.length][src.length];
        for (int i = 0; i < src.length; i++) {
            System.arraycopy(src[i], 0, dst[i], 0, src.length);
        }
        return dst;
    }
}
