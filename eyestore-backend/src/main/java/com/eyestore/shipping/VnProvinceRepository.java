package com.eyestore.shipping;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface VnProvinceRepository extends JpaRepository<VnProvince, String> {
    List<VnProvince> findByIsActiveTrueOrderByNameAsc();
    Optional<VnProvince> findByCodeAndIsActiveTrue(String code);
    List<VnProvince> findAllByOrderByNameAsc();
}
