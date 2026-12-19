package com.eyestore.user;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface UserAddressRepository extends JpaRepository<UserAddress, String> {
    List<UserAddress> findByUserIdOrderByIsDefaultDescUpdatedAtDesc(String userId);
}
