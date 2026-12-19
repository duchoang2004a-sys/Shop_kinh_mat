package com.eyestore.shipping;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "shipping_status_history")
public class ShippingStatusHistory {
    @Id
    @Column(length = 64)
    private String id;

    @Column(name = "shipment_id", nullable = false, length = 64)
    private String shipmentId;

    @Column(nullable = false, length = 40)
    private String status;

    private String note;

    @Column(name = "actor_id", nullable = false, length = 64)
    private String actorId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getShipmentId() { return shipmentId; }
    public void setShipmentId(String shipmentId) { this.shipmentId = shipmentId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getActorId() { return actorId; }
    public void setActorId(String actorId) { this.actorId = actorId; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
