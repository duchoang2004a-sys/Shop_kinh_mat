package com.eyestore.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BankTransferConfigRepository extends JpaRepository<BankTransferConfig, String> {
    Optional<BankTransferConfig> findFirstByIsActiveTrueOrderByUpdatedAtDesc();
}
