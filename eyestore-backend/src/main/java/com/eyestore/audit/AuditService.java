package com.eyestore.audit;

import com.eyestore.common.RequestLoggingFilter;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuditService {
    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void log(String actorId, String actorRole, String action, String targetType, String targetId,
                    String oldValue, String newValue, String reason) {
        AuditLog entry = new AuditLog();
        entry.setId(UUID.randomUUID().toString());
        entry.setActorId(actorId);
        entry.setActorRole(actorRole);
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setOldValue(oldValue);
        entry.setNewValue(newValue);
        entry.setReason(reason);
        entry.setRequestId(MDC.get(RequestLoggingFilter.REQUEST_ID_KEY));
        entry.setCreatedAt(Instant.now());
        auditLogRepository.save(entry);
    }
}
