package com.senac.viajaapi;
import java.time.LocalDateTime;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity
@Table(name = "trip_checklist_items")
public class TripChecklistItem {
    @Id
    @Column(length = 36)
    private String id;
    @Column(name = "trip_id", nullable = false)
    private Long tripId;
    @ManyToOne(optional = false)
    @JoinColumn(name = "trip_id", insertable = false, updatable = false)
    private Trip trip;
    @Column(nullable = false, length = 240)
    private String label;
    @Column(nullable = false)
    private boolean completed;
    private LocalDateTime createdAt;
    public TripChecklistItem() {
    }
    public TripChecklistItem(String id, Trip trip, String label, boolean completed) {
        this.id = id;
        this.trip = trip;
        this.tripId = trip.getId();
        this.label = label;
        this.completed = completed;
        this.createdAt = LocalDateTime.now();
    }
    public String getId() {
        return id;
    }
    public Long getTripId() {
        return tripId;
    }
    @JsonIgnore
    public Trip getTrip() {
        return trip;
    }
    public String getLabel() {
        return label;
    }
    public void setLabel(String label) {
        this.label = label;
    }
    public boolean isCompleted() {
        return completed;
    }
    public void setCompleted(boolean completed) {
        this.completed = completed;
    }
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
