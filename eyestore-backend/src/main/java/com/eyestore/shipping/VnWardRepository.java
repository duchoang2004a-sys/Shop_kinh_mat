package com.eyestore.shipping;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface VnWardRepository extends JpaRepository<VnWard, String> {
    List<VnWard> findByProvinceCodeAndIsActiveTrueOrderByNameAsc(String provinceCode);
    List<VnWard> findByIsActiveTrueOrderByNameAsc();
}
