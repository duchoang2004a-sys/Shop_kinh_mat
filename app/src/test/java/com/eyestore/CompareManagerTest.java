package com.eyestore;

import com.eyestore.data.model.ProductDto;
import com.eyestore.domain.rules.CompareManager;
import org.junit.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.Assert.*;

public class CompareManagerTest {

    @Test
    public void enforcesMaxThreeAndReplaceBehavior() {
        CompareManager mgr = new CompareManager();
        assertEquals(CompareManager.AddStatus.ADDED, mgr.tryAdd(prod("P1", "ACTIVE")).status);
        assertEquals(CompareManager.AddStatus.ALREADY_PRESENT, mgr.tryAdd(prod("P1", "ACTIVE")).status);
        assertEquals(CompareManager.AddStatus.INVALID, mgr.tryAdd(prod("P0", "INACTIVE")).status);
        assertEquals(CompareManager.AddStatus.ADDED, mgr.tryAdd(prod("P2", "ACTIVE")).status);
        assertEquals(CompareManager.AddStatus.ADDED, mgr.tryAdd(prod("P3", "ACTIVE")).status);

        CompareManager.AddResult fourth = mgr.tryAdd(prod("P4", "ACTIVE"));
        assertEquals(CompareManager.AddStatus.FULL_NEEDS_REPLACE, fourth.status);
        assertEquals(3, mgr.count());

        assertTrue(mgr.replaceAt(1, prod("P4", "ACTIVE")));
        assertFalse(mgr.contains("P2"));
        assertTrue(mgr.contains("P4"));

        assertTrue(mgr.removeById("P1"));
        assertEquals(2, mgr.count());
    }

    @Test
    public void buildsComparisonMatrixAndDetectsInactiveProducts() {
        ProductDto p1 = prod("P1", "ACTIVE");
        ProductDto p2 = prod("P2", "INACTIVE");
        List<String> inactive = CompareManager.findInactiveProductIds(List.of(p1, p2));
        assertEquals(List.of("P2"), inactive);

        List<CompareManager.ComparisonRow> rows = CompareManager.buildComparisonRows(List.of(p1, p2));
        assertEquals(10, rows.size());
        assertEquals("Giá bán", rows.get(0).label);
        assertEquals("Ngừng kinh doanh", rows.get(rows.size() - 1).values.get(1));
    }

    private ProductDto prod(String id, String status) {
        ProductDto p = new ProductDto();
        p.id = id;
        p.name = "Product " + id;
        p.brandName = "Brand";
        p.categoryName = "Gọng";
        p.salePrice = new BigDecimal("1500000");
        p.availableQuantity = 10;
        p.weightGrams = 18;
        p.status = status;
        return p;
    }
}
