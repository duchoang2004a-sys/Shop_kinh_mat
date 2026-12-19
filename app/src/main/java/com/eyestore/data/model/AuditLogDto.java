package com.eyestore.data.model;

public class AuditLogDto {
    public String id;
    public String actorId;
    public String actorRole;
    public String action;
    public String targetType;
    public String targetId;
    public String oldValue;
    public String newValue;
    public String reason;
    public String createdAt;
}
