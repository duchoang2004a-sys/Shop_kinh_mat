package com.eyestore;

import com.eyestore.domain.rules.VietnamAddressCatalog;
import org.junit.Before;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.*;

public class VietnamAddressCatalogTest {

    @Before
    public void setUp() {
        VietnamAddressCatalog.resetDefaultCatalog();
    }

    @Test
    public void searchSupportsAccentedUnaccentedAndInitials() {
        List<VietnamAddressCatalog.ProvinceItem> hcm1 = VietnamAddressCatalog.searchProvinces("ho chi minh");
        List<VietnamAddressCatalog.ProvinceItem> hcm2 = VietnamAddressCatalog.searchProvinces("Hồ Chí Minh");
        List<VietnamAddressCatalog.ProvinceItem> hcm3 = VietnamAddressCatalog.searchProvinces("hcm");
        assertFalse(hcm1.isEmpty());
        assertEquals("79", hcm1.get(0).code);
        assertEquals("79", hcm2.get(0).code);
        assertEquals("79", hcm3.get(0).code);

        List<VietnamAddressCatalog.WardItem> wards = VietnamAddressCatalog.searchWards("79", "ben nghe");
        assertFalse(wards.isEmpty());
        assertEquals("79_01", wards.get(0).code);
    }

    @Test
    public void validatesVietnamGeofenceIncludingIslandsAndRejectsForeignCoords() {
        assertTrue(VietnamAddressCatalog.isWithinVietnamServiceArea(10.7769, 106.7009)); // TP.HCM
        assertTrue(VietnamAddressCatalog.isWithinVietnamServiceArea(21.0285, 105.8542)); // Ha Noi
        assertTrue(VietnamAddressCatalog.isWithinVietnamServiceArea(10.22, 103.97));     // Phu Quoc

        assertFalse(VietnamAddressCatalog.isWithinVietnamServiceArea(35.6762, 139.6503)); // Tokyo
        assertFalse(VietnamAddressCatalog.isWithinVietnamServiceArea(40.7128, -74.0060)); // New York
    }

    @Test
    public void computesReasonableStraightLineHaversineDistance() {
        double kmHcmToHanoi = VietnamAddressCatalog.haversineKm(10.7769, 106.7009, 21.0285, 105.8542);
        assertTrue(kmHcmToHanoi > 1100.0 && kmHcmToHanoi < 1200.0);

        double kmSameSpot = VietnamAddressCatalog.haversineKm(10.7745, 106.7036, 10.7745, 106.7036);
        assertEquals(0.0, kmSameSpot, 0.01);
    }
}
