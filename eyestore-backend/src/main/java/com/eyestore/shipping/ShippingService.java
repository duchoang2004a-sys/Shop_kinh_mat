package com.eyestore.shipping;

import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

@Service
public class ShippingService {
    private final ShippingFeeRuleRepository ruleRepository;
    private final VietnamGeoCatalogService geoCatalogService;

    public ShippingService(ShippingFeeRuleRepository ruleRepository, VietnamGeoCatalogService geoCatalogService) {
        this.ruleRepository = ruleRepository;
        this.geoCatalogService = geoCatalogService;
    }

    public ShippingQuote calculateQuote(String province, Double latitude, Double longitude,
                                        BigDecimal subtotal, boolean simulateMapFailure) {
        return calculateQuote(null, province, latitude, longitude, subtotal, simulateMapFailure);
    }

    public ShippingQuote calculateQuote(String provinceCode, String province,
                                        Double latitude, Double longitude,
                                        BigDecimal subtotal, boolean manualFallback) {
        geoCatalogService.validateServiceableDivision(provinceCode, province);

        ShippingFeeRule rule = ruleRepository.findFirstByIsActiveTrue().orElseGet(this::defaultRule);
        double warehouseLat = rule.getWarehouseLat() != null ? rule.getWarehouseLat().doubleValue() : 10.7745;
        double warehouseLng = rule.getWarehouseLng() != null ? rule.getWarehouseLng().doubleValue() : 106.7036;
        String warehouseName = rule.getWarehouseName() != null ? rule.getWarehouseName() : "Kho Trung Tâm EyeStore TP.HCM";

        Optional<VnProvince> matchedProvince = geoCatalogService.resolveProvince(provinceCode, province);
        BigDecimal zoneSurcharge = matchedProvince.map(VnProvince::getSurcharge).orElse(BigDecimal.ZERO);

        BigDecimal safeSubtotal = subtotal != null ? subtotal : BigDecimal.ZERO;

        if (!manualFallback && (latitude == null || longitude == null)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_COORDINATES,
                    "Thiếu tọa độ giao hàng hợp lệ. Vui lòng chọn vị trí trên bản đồ Việt Nam hoặc bật chế độ nhập địa chỉ thủ công.");
        }

        if (manualFallback || latitude == null || longitude == null) {
            BigDecimal baseOriginal = rule.getFallbackFee().add(zoneSurcharge).setScale(0, RoundingMode.HALF_UP);
            BigDecimal discount = computeDiscount(safeSubtotal, baseOriginal, rule);
            BigDecimal finalFee = baseOriginal.subtract(discount).max(BigDecimal.ZERO);
            String mode = (safeSubtotal.compareTo(rule.getFreeShippingThreshold()) >= 0) ? "FREE_THRESHOLD" : "MANUAL_FALLBACK";
            return new ShippingQuote(
                    finalFee,
                    baseOriginal,
                    discount,
                    null,
                    false,
                    mode,
                    warehouseName,
                    warehouseLat,
                    warehouseLng,
                    "Chế độ địa chỉ thủ công (không ước lượng tọa độ): áp dụng cước tiêu chuẩn theo khu vực."
            );
        }

        if (!VietnamGeoCatalogService.isValidGeographicCoordinate(latitude, longitude)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.INVALID_COORDINATES,
                    "Tọa độ giao hàng không hợp lệ. Vui lòng chọn lại trên bản đồ.");
        }

        if (!VietnamGeoCatalogService.isWithinVietnamServiceArea(latitude, longitude)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, ErrorCode.OUTSIDE_DELIVERY_AREA,
                    "Vị trí ghim trên bản đồ nằm ngoài phạm vi phục vụ giao hàng tại Việt Nam.");
        }

        double straightLineKm = haversineKm(warehouseLat, warehouseLng, latitude, longitude);
        BigDecimal estimatedDistanceKm = BigDecimal.valueOf(straightLineKm).setScale(2, RoundingMode.HALF_UP);

        BigDecimal distanceFee;
        if (estimatedDistanceKm.compareTo(rule.getTier1MaxKm()) <= 0) {
            distanceFee = rule.getBaseFee();
        } else if (estimatedDistanceKm.compareTo(rule.getTier2MaxKm()) <= 0) {
            BigDecimal extraKm = estimatedDistanceKm.subtract(rule.getTier1MaxKm());
            distanceFee = rule.getBaseFee().add(extraKm.multiply(rule.getTier2PerKmFee()))
                    .setScale(0, RoundingMode.HALF_UP);
        } else {
            BigDecimal tier2Km = rule.getTier2MaxKm().subtract(rule.getTier1MaxKm());
            distanceFee = rule.getBaseFee()
                    .add(tier2Km.multiply(rule.getTier2PerKmFee()))
                    .add(rule.getRemoteSurcharge())
                    .setScale(0, RoundingMode.HALF_UP);
        }

        BigDecimal originalFee = distanceFee.add(zoneSurcharge).setScale(0, RoundingMode.HALF_UP);
        BigDecimal discount = computeDiscount(safeSubtotal, originalFee, rule);
        BigDecimal finalFee = originalFee.subtract(discount).max(BigDecimal.ZERO);

        String mode = (safeSubtotal.compareTo(rule.getFreeShippingThreshold()) >= 0)
                ? "FREE_THRESHOLD"
                : "HAVERSINE_ESTIMATED";

        String note = "Khoảng cách đường chim bay ước tính (Haversine, không phải lộ trình đường bộ thực tế): "
                + estimatedDistanceKm + " km từ " + warehouseName + ".";
        if (discount.compareTo(BigDecimal.ZERO) > 0) {
            note += " Đã áp dụng giảm phí vận chuyển.";
        }

        return new ShippingQuote(
                finalFee,
                originalFee,
                discount,
                estimatedDistanceKm,
                true,
                mode,
                warehouseName,
                warehouseLat,
                warehouseLng,
                note
        );
    }

    private BigDecimal computeDiscount(BigDecimal subtotal, BigDecimal originalFee, ShippingFeeRule rule) {
        if (originalFee == null || originalFee.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO;
        }
        if (rule.getFreeShippingThreshold() != null
                && subtotal.compareTo(rule.getFreeShippingThreshold()) >= 0) {
            return originalFee;
        }
        if (rule.getShippingDiscountAmount() != null
                && rule.getShippingDiscountAmount().compareTo(BigDecimal.ZERO) > 0
                && rule.getShippingDiscountMinSubtotal() != null
                && subtotal.compareTo(rule.getShippingDiscountMinSubtotal()) >= 0) {
            return rule.getShippingDiscountAmount().min(originalFee);
        }
        return BigDecimal.ZERO;
    }

    private ShippingFeeRule defaultRule() {
        ShippingFeeRule r = new ShippingFeeRule();
        r.setId("rule_default");
        r.setRuleName("Bảng phí Haversine mặc định");
        r.setWarehouseName("Kho Trung Tâm EyeStore TP.HCM");
        r.setWarehouseLat(BigDecimal.valueOf(10.7745));
        r.setWarehouseLng(BigDecimal.valueOf(106.7036));
        r.setBaseFee(BigDecimal.valueOf(25_000));
        r.setTier1MaxKm(BigDecimal.valueOf(5));
        r.setTier2MaxKm(BigDecimal.valueOf(15));
        r.setTier2PerKmFee(BigDecimal.valueOf(4_000));
        r.setRemoteSurcharge(BigDecimal.valueOf(35_000));
        r.setFallbackFee(BigDecimal.valueOf(35_000));
        r.setFreeShippingThreshold(BigDecimal.valueOf(2_500_000));
        r.setShippingDiscountAmount(BigDecimal.valueOf(10_000));
        r.setShippingDiscountMinSubtotal(BigDecimal.valueOf(800_000));
        r.setActive(true);
        return r;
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

    public record ShippingQuote(
            BigDecimal shippingFee,
            BigDecimal originalShippingFee,
            BigDecimal shippingDiscount,
            BigDecimal distanceKm,
            boolean distanceEstimated,
            String calculationMode,
            String warehouseName,
            double warehouseLat,
            double warehouseLng,
            String note
    ) {}
}
