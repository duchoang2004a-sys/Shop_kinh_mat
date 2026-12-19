package com.eyestore.shipping;

import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;

@Service
public class VietnamGeoCatalogService {
    public static final String DATASET_VERSION = "VN-2TIER-2025.07";
    public static final String DATASET_SOURCE = "Danh mục đơn vị hành chính Việt Nam 2 cấp (Tỉnh/TP - Phường/Xã) đóng gói nội bộ EyeStore";

    // Mainland Vietnam approximate border polygon (lat, lng)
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

    private final VnProvinceRepository provinceRepository;
    private final VnWardRepository wardRepository;

    public VietnamGeoCatalogService(VnProvinceRepository provinceRepository, VnWardRepository wardRepository) {
        this.provinceRepository = provinceRepository;
        this.wardRepository = wardRepository;
    }

    public Map<String, Object> getCatalogPayload() {
        List<VnProvince> provinces = provinceRepository.findByIsActiveTrueOrderByNameAsc();
        List<VnWard> wards = wardRepository.findByIsActiveTrueOrderByNameAsc();
        return Map.of(
                "datasetVersion", DATASET_VERSION,
                "datasetSource", DATASET_SOURCE,
                "structure", "TWO_TIER_PROVINCE_WARD",
                "provinces", provinces,
                "wards", wards
        );
    }

    public List<VnProvince> listActiveProvinces() {
        return provinceRepository.findByIsActiveTrueOrderByNameAsc();
    }

    public List<VnWard> listWardsByProvince(String provinceCode) {
        if (provinceCode == null || provinceCode.isBlank()) {
            return List.of();
        }
        return wardRepository.findByProvinceCodeAndIsActiveTrueOrderByNameAsc(provinceCode.trim());
    }

    public List<Map<String, Object>> search(String query, String provinceCode) {
        String norm = normalizeText(query);
        List<VnProvince> provinces = provinceRepository.findByIsActiveTrueOrderByNameAsc();
        Map<String, VnProvince> provinceMap = new LinkedHashMap<>();
        for (VnProvince p : provinces) {
            provinceMap.put(p.getCode(), p);
        }

        List<Map<String, Object>> results = new ArrayList<>();
        if (provinceCode == null || provinceCode.isBlank()) {
            for (VnProvince p : provinces) {
                if (norm.isEmpty() || p.getNormalizedName().contains(norm)) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("type", "PROVINCE");
                    row.put("code", p.getCode());
                    row.put("name", p.getName());
                    row.put("provinceCode", p.getCode());
                    row.put("provinceName", p.getName());
                    row.put("wardCode", null);
                    row.put("wardName", null);
                    row.put("unitType", "Tỉnh/Thành phố");
                    row.put("centerLat", p.getCenterLat());
                    row.put("centerLng", p.getCenterLng());
                    row.put("latitude", p.getCenterLat());
                    row.put("longitude", p.getCenterLng());
                    row.put("regionZone", p.getRegionZone());
                    results.add(row);
                }
            }
        }

        List<VnWard> wards = (provinceCode != null && !provinceCode.isBlank())
                ? wardRepository.findByProvinceCodeAndIsActiveTrueOrderByNameAsc(provinceCode.trim())
                : wardRepository.findByIsActiveTrueOrderByNameAsc();

        for (VnWard w : wards) {
            VnProvince p = provinceMap.get(w.getProvinceCode());
            if (p == null) continue;
            String combinedNorm = w.getNormalizedName() + " " + p.getNormalizedName();
            if (norm.isEmpty() || w.getNormalizedName().contains(norm) || combinedNorm.contains(norm)) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("type", "WARD");
                row.put("code", w.getCode());
                row.put("name", w.getName());
                row.put("provinceCode", p.getCode());
                row.put("provinceName", p.getName());
                row.put("wardCode", w.getCode());
                row.put("wardName", w.getName());
                row.put("unitType", w.getUnitType());
                row.put("centerLat", w.getCenterLat());
                row.put("centerLng", w.getCenterLng());
                row.put("latitude", w.getCenterLat());
                row.put("longitude", w.getCenterLng());
                row.put("regionZone", p.getRegionZone());
                results.add(row);
            }
            if (results.size() >= 60) break;
        }
        return results;
    }

    public Optional<VnProvince> resolveProvince(String provinceCode, String provinceName) {
        if (provinceCode != null && !provinceCode.isBlank()) {
            Optional<VnProvince> byCode = provinceRepository.findById(provinceCode.trim());
            if (byCode.isPresent()) return byCode;
        }
        if (provinceName == null || provinceName.isBlank()) return Optional.empty();
        String norm = normalizeText(provinceName);
        for (VnProvince p : provinceRepository.findAllByOrderByNameAsc()) {
            if (p.getNormalizedName().equals(norm)
                    || p.getNormalizedName().contains(norm)
                    || norm.contains(p.getNormalizedName())) {
                return Optional.of(p);
            }
        }
        return Optional.empty();
    }

    public void validateServiceableDivision(String provinceCode, String provinceName) {
        if (provinceName != null && normalizeText(provinceName).contains("ngoai vung")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.OUTSIDE_DELIVERY_AREA,
                    "Địa chỉ hiện nằm ngoài vùng hỗ trợ giao hàng tiêu chuẩn tại Việt Nam.");
        }
        Optional<VnProvince> matched = resolveProvince(provinceCode, provinceName);
        if (matched.isPresent() && !matched.get().isActive()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.OUTSIDE_DELIVERY_AREA,
                    "Tỉnh/Thành phố " + matched.get().getName() + " hiện đang tạm ngưng phục vụ giao hàng.");
        }
    }

    public void setProvinceActive(String provinceCode, boolean active, BigDecimal surcharge) {
        VnProvince province = provinceRepository.findById(provinceCode)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy Tỉnh/Thành phố với mã: " + provinceCode));
        province.setActive(active);
        if (surcharge != null && surcharge.compareTo(BigDecimal.ZERO) >= 0) {
            province.setSurcharge(surcharge);
        }
        provinceRepository.save(province);
    }

    public static boolean isWithinVietnamServiceArea(double lat, double lng) {
        if (Double.isNaN(lat) || Double.isNaN(lng)) return false;
        // Phu Quoc & Con Dao island service pockets
        if (lat >= 9.95 && lat <= 10.48 && lng >= 103.82 && lng <= 104.12) return true;
        if (lat >= 8.60 && lat <= 8.76 && lng >= 106.52 && lng <= 106.68) return true;
        // Mainland polygon check
        return pointInPolygon(lat, lng, VIETNAM_MAINLAND_POLYGON);
    }

    public static boolean isValidGeographicCoordinate(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isNaN(lng)
                && lat >= -90.0 && lat <= 90.0 && lng >= -180.0 && lng <= 180.0;
    }

    private static boolean pointInPolygon(double lat, double lng, double[][] poly) {
        boolean inside = false;
        for (int i = 0, j = poly.length - 1; i < poly.length; j = i++) {
            double yi = poly[i][0], xi = poly[i][1];
            double yj = poly[j][0], xj = poly[j][1];
            boolean intersect = ((yi > lat) != (yj > lat))
                    && (lng < (xj - xi) * (lat - yi) / ((yj - yi) == 0 ? 1e-12 : (yj - yi)) + xi);
            if (intersect) inside = !inside;
        }
        return inside;
    }

    public static String normalizeText(String raw) {
        if (raw == null) return "";
        String temp = raw.replace('đ', 'd').replace('Đ', 'D');
        temp = Normalizer.normalize(temp, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return temp.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }
}
