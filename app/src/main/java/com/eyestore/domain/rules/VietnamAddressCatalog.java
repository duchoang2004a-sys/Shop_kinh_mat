package com.eyestore.domain.rules;

import java.text.Normalizer;
import java.util.*;

public final class VietnamAddressCatalog {
    public static final String DATASET_VERSION = "VN-2TIER-2025.07";
    public static final String DATASET_SOURCE = "Danh mục đơn vị hành chính Việt Nam 2 cấp (Tỉnh/TP - Phường/Xã) đóng gói nội bộ EyeStore";

    public static class ProvinceItem {
        public final String code;
        public final String name;
        public final String normalizedName;
        public final String regionZone;
        public final double centerLat;
        public final double centerLng;
        public final boolean active;

        public ProvinceItem(String code, String name, String regionZone, double centerLat, double centerLng, boolean active) {
            this.code = code;
            this.name = name;
            this.normalizedName = normalizeVietnamese(name);
            this.regionZone = regionZone;
            this.centerLat = centerLat;
            this.centerLng = centerLng;
            this.active = active;
        }
    }

    public static class WardItem {
        public final String code;
        public final String provinceCode;
        public final String name;
        public final String normalizedName;
        public final double centerLat;
        public final double centerLng;
        public final boolean active;

        public WardItem(String code, String provinceCode, String name, double centerLat, double centerLng, boolean active) {
            this.code = code;
            this.provinceCode = provinceCode;
            this.name = name;
            this.normalizedName = normalizeVietnamese(name);
            this.centerLat = centerLat;
            this.centerLng = centerLng;
            this.active = active;
        }
    }

    private static final double[][] VIETNAM_MAINLAND_POLYGON = {
            {21.53, 108.05}, {21.85, 106.75}, {22.82, 106.72}, {23.39, 105.35},
            {22.80, 103.95}, {22.65, 102.14}, {21.55, 103.10}, {20.65, 104.45},
            {19.45, 104.10}, {18.40, 105.15}, {17.05, 106.45}, {16.10, 107.30},
            {14.65, 107.55}, {13.40, 107.45}, {12.10, 107.50}, {11.65, 106.25},
            {11.05, 105.85}, {10.75, 105.10}, {10.45, 104.45}, {9.45, 104.85},
            {8.58, 104.72},  {8.62, 105.25},  {9.55, 106.35},  {10.35, 107.15},
            {10.92, 108.28}, {11.65, 109.20}, {12.95, 109.45}, {14.55, 109.18},
            {16.08, 108.35}, {17.55, 106.72}, {19.75, 105.98}, {20.78, 106.92},
            {21.28, 107.65}
    };

    private static final List<ProvinceItem> PROVINCES = new ArrayList<>();
    private static final List<WardItem> WARDS = new ArrayList<>();

    static {
        resetDefaultCatalog();
    }

    private VietnamAddressCatalog() {}

    public static synchronized void resetDefaultCatalog() {
        PROVINCES.clear();
        WARDS.clear();

        addProvince("79", "TP. Hồ Chí Minh", "SOUTH_HUB", 10.7769, 106.7009);
        addWard("79_01", "79", "Phường Bến Nghé", 10.7798, 106.7019);
        addWard("79_02", "79", "Phường Bến Thành", 10.7725, 106.6980);
        addWard("79_03", "79", "Phường Tân Định", 10.7905, 106.6887);
        addWard("79_04", "79", "Phường Võ Thị Sáu", 10.7834, 106.6873);
        addWard("79_05", "79", "Phường Thảo Điền", 10.8025, 106.7336);
        addWard("79_06", "79", "Phường Phú Mỹ Hưng (Tân Phú)", 10.7294, 106.7219);
        addWard("79_07", "79", "Phường Linh Xuân", 10.8732, 106.7689);

        addProvince("01", "Thành phố Hà Nội", "NORTH_HUB", 21.0285, 105.8542);
        addWard("01_01", "01", "Phường Hàng Bài", 21.0243, 105.8535);
        addWard("01_02", "01", "Phường Tràng Tiền", 21.0248, 105.8576);
        addWard("01_03", "01", "Phường Điện Biên", 21.0322, 105.8404);
        addWard("01_04", "01", "Phường Láng Hạ", 21.0158, 105.8141);
        addWard("01_05", "01", "Phường Dịch Vọng", 21.0338, 105.7901);
        addWard("01_06", "01", "Phường Thụy Khuê", 21.0442, 105.8260);
        addWard("01_07", "01", "Phường Nguyễn Trãi", 20.9718, 105.7782);

        addProvince("48", "Thành phố Đà Nẵng", "CENTRAL_HUB", 16.0544, 108.2022);
        addWard("48_01", "48", "Phường Hải Châu", 16.0694, 108.2226);
        addWard("48_02", "48", "Phường Thạch Thang", 16.0772, 108.2165);
        addWard("48_03", "48", "Phường An Hải Bắc", 16.0736, 108.2392);
        addWard("48_04", "48", "Phường Mỹ An", 16.0468, 108.2429);

        addProvince("31", "Thành phố Hải Phòng", "NORTH_COAST", 20.8449, 106.6881);
        addWard("31_01", "31", "Phường Hoàng Văn Thụ", 20.8615, 106.6815);
        addWard("31_02", "31", "Phường Máy Tơ", 20.8648, 106.6970);
        addWard("31_03", "31", "Phường Cát Dài", 20.8548, 106.6749);

        addProvince("92", "Thành phố Cần Thơ", "MEKONG_HUB", 10.0452, 105.7469);
        addWard("92_01", "92", "Phường Tân An", 10.0321, 105.7867);
        addWard("92_02", "92", "Phường Xuân Khánh", 10.0252, 105.7712);
        addWard("92_03", "92", "Phường Hưng Phú", 10.0175, 105.7885);

        addProvince("46", "Thành phố Huế", "CENTRAL_REGION", 16.4637, 107.5909);
        addWard("46_01", "46", "Phường Vĩnh Ninh", 16.4586, 107.5855);
        addWard("46_02", "46", "Phường Phú Hội", 16.4660, 107.5964);

        addProvince("56", "Tỉnh Khánh Hòa", "SOUTH_CENTRAL", 12.2388, 109.1967);
        addWard("56_01", "56", "Phường Lộc Thọ", 12.2391, 109.1945);
        addWard("56_02", "56", "Phường Tân Lập", 12.2444, 109.1886);

        addProvince("75", "Tỉnh Đồng Nai", "SOUTHEAST", 10.9574, 106.8427);
        addWard("75_01", "75", "Phường Thống Nhất", 10.9533, 106.8359);
        addWard("75_02", "75", "Phường Tân Mai", 10.9612, 106.8545);

        addProvince("68", "Tỉnh Lâm Đồng", "HIGHLANDS", 11.9404, 108.4583);
        addWard("68_01", "68", "Phường 1 - Đà Lạt", 11.9420, 108.4383);
        addWard("68_02", "68", "Phường 2 - Đà Lạt", 11.9485, 108.4342);
    }

    public static synchronized void replaceFromRemote(List<ProvinceItem> remoteProvinces, List<WardItem> remoteWards) {
        if (remoteProvinces == null || remoteProvinces.isEmpty()) return;
        PROVINCES.clear();
        PROVINCES.addAll(remoteProvinces);
        if (remoteWards != null && !remoteWards.isEmpty()) {
            WARDS.clear();
            WARDS.addAll(remoteWards);
        }
    }

    private static void addProvince(String code, String name, String zone, double lat, double lng) {
        PROVINCES.add(new ProvinceItem(code, name, zone, lat, lng, true));
    }

    private static void addWard(String code, String provinceCode, String name, double lat, double lng) {
        WARDS.add(new WardItem(code, provinceCode, name, lat, lng, true));
    }

    public static synchronized List<ProvinceItem> getActiveProvinces() {
        List<ProvinceItem> out = new ArrayList<>();
        for (ProvinceItem p : PROVINCES) {
            if (p.active) out.add(p);
        }
        return out;
    }

    public static synchronized List<ProvinceItem> searchProvinces(String query) {
        String norm = normalizeVietnamese(query);
        List<ProvinceItem> out = new ArrayList<>();
        for (ProvinceItem p : PROVINCES) {
            if (!p.active) continue;
            if (norm.isEmpty() || p.normalizedName.contains(norm) || matchesInitials(p.normalizedName, norm)) {
                out.add(p);
            }
        }
        return out;
    }

    public static synchronized List<WardItem> getWardsByProvince(String provinceCode) {
        List<WardItem> out = new ArrayList<>();
        if (provinceCode == null || provinceCode.isBlank()) return out;
        for (WardItem w : WARDS) {
            if (w.active && provinceCode.equals(w.provinceCode)) {
                out.add(w);
            }
        }
        return out;
    }

    public static synchronized List<WardItem> searchWards(String provinceCode, String query) {
        String norm = normalizeVietnamese(query);
        List<WardItem> out = new ArrayList<>();
        for (WardItem w : WARDS) {
            if (!w.active) continue;
            if (provinceCode != null && !provinceCode.isBlank() && !provinceCode.equals(w.provinceCode)) continue;
            if (norm.isEmpty() || w.normalizedName.contains(norm)) {
                out.add(w);
            }
        }
        return out;
    }

    public static synchronized ProvinceItem findProvinceByNameOrCode(String codeOrName) {
        if (codeOrName == null || codeOrName.isBlank()) return null;
        String norm = normalizeVietnamese(codeOrName);
        for (ProvinceItem p : PROVINCES) {
            if (p.code.equalsIgnoreCase(codeOrName.trim())
                    || p.normalizedName.equals(norm)
                    || p.normalizedName.contains(norm)
                    || norm.contains(p.normalizedName)) {
                return p;
            }
        }
        return null;
    }

    public static synchronized WardItem findNearestWard(double lat, double lng) {
        WardItem best = null;
        double bestDist = Double.MAX_VALUE;
        for (WardItem w : WARDS) {
            double d = haversineKm(lat, lng, w.centerLat, w.centerLng);
            if (d < bestDist) {
                bestDist = d;
                best = w;
            }
        }
        return best;
    }

    public static synchronized ProvinceItem findNearestProvince(double lat, double lng) {
        ProvinceItem best = null;
        double bestDist = Double.MAX_VALUE;
        for (ProvinceItem p : PROVINCES) {
            double d = haversineKm(lat, lng, p.centerLat, p.centerLng);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    public static boolean isWithinVietnamServiceArea(double lat, double lng) {
        if (Double.isNaN(lat) || Double.isNaN(lng)) return false;
        if (lat >= 9.95 && lat <= 10.48 && lng >= 103.82 && lng <= 104.12) return true;
        if (lat >= 8.60 && lat <= 8.76 && lng >= 106.52 && lng <= 106.68) return true;
        boolean inside = false;
        for (int i = 0, j = VIETNAM_MAINLAND_POLYGON.length - 1; i < VIETNAM_MAINLAND_POLYGON.length; j = i++) {
            double yi = VIETNAM_MAINLAND_POLYGON[i][0], xi = VIETNAM_MAINLAND_POLYGON[i][1];
            double yj = VIETNAM_MAINLAND_POLYGON[j][0], xj = VIETNAM_MAINLAND_POLYGON[j][1];
            boolean intersect = ((yi > lat) != (yj > lat))
                    && (lng < (xj - xi) * (lat - yi) / ((yj - yi) == 0 ? 1e-12 : (yj - yi)) + xi);
            if (intersect) inside = !inside;
        }
        return inside;
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public static String normalizeVietnamese(String raw) {
        if (raw == null) return "";
        String temp = raw.replace('đ', 'd').replace('Đ', 'D');
        temp = Normalizer.normalize(temp, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return temp.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private static boolean matchesInitials(String normalizedName, String normQuery) {
        if ("hcm".equals(normQuery) || "tphcm".equals(normQuery) || "sg".equals(normQuery)) {
            return normalizedName.contains("ho chi minh");
        }
        if ("hn".equals(normQuery)) return normalizedName.contains("ha noi");
        if ("dn".equals(normQuery)) return normalizedName.contains("da nang");
        if ("hp".equals(normQuery)) return normalizedName.contains("hai phong");
        if ("ct".equals(normQuery)) return normalizedName.contains("can tho");
        return false;
    }

    public static double[][] getMainlandPolygon() {
        return VIETNAM_MAINLAND_POLYGON;
    }
}
