package com.eyestore.shipping;

import com.eyestore.common.ApiResponse;
import com.eyestore.common.BusinessException;
import com.eyestore.common.ErrorCode;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/shipping")
public class ShippingController {
    private final ShippingService shippingService;
    private final ShipmentRepository shipmentRepository;
    private final ShippingStatusHistoryRepository statusHistoryRepository;
    private final VietnamGeoCatalogService geoCatalogService;

    public ShippingController(
            ShippingService shippingService,
            ShipmentRepository shipmentRepository,
            ShippingStatusHistoryRepository statusHistoryRepository,
            VietnamGeoCatalogService geoCatalogService
    ) {
        this.shippingService = shippingService;
        this.shipmentRepository = shipmentRepository;
        this.statusHistoryRepository = statusHistoryRepository;
        this.geoCatalogService = geoCatalogService;
    }

    @PostMapping("/quote")
    public ApiResponse<ShippingService.ShippingQuote> quote(@RequestBody Map<String, Object> body) {
        String provinceCode = body.get("provinceCode") != null ? String.valueOf(body.get("provinceCode")) : null;
        String province = body.get("province") != null ? String.valueOf(body.get("province")) : "";
        Double lat = body.get("latitude") instanceof Number n ? n.doubleValue() : null;
        Double lng = body.get("longitude") instanceof Number n ? n.doubleValue() : null;
        BigDecimal subtotal = body.get("subtotal") instanceof Number n
                ? BigDecimal.valueOf(n.doubleValue()) : BigDecimal.ZERO;
        boolean manualFallback = Boolean.TRUE.equals(body.get("manualFallback"))
                || Boolean.TRUE.equals(body.get("simulateMapFailure"));
        return ApiResponse.ok(shippingService.calculateQuote(provinceCode, province, lat, lng, subtotal, manualFallback));
    }

    @GetMapping("/vietnam-divisions")
    public ApiResponse<Map<String, Object>> vietnamDivisions() {
        return ApiResponse.ok(geoCatalogService.getCatalogPayload());
    }

    @GetMapping("/vietnam-divisions/provinces")
    public ApiResponse<List<VnProvince>> provinces() {
        return ApiResponse.ok(geoCatalogService.listActiveProvinces());
    }

    @GetMapping("/vietnam-divisions/wards")
    public ApiResponse<List<VnWard>> wards(@RequestParam String provinceCode) {
        return ApiResponse.ok(geoCatalogService.listWardsByProvince(provinceCode));
    }

    @GetMapping("/vietnam-divisions/search")
    public ApiResponse<List<Map<String, Object>>> searchDivisions(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestParam(required = false) String provinceCode
    ) {
        return ApiResponse.ok(geoCatalogService.search(q, provinceCode));
    }

    @GetMapping("/{orderId}")
    public ApiResponse<Map<String, Object>> getShipment(@PathVariable String orderId) {
        Shipment s = shipmentRepository.findByOrderId(orderId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
                        "Không tìm thấy thông tin vận chuyển."));
        return ApiResponse.ok(Map.of(
                "shipment", s,
                "history", statusHistoryRepository.findByShipmentIdOrderByCreatedAtAsc(s.getId())
        ));
    }
}
