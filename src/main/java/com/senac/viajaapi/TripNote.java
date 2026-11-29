package com.senac.viajaapi;

import java.time.LocalDateTime;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Table(name = "trip_notes", uniqueConstraints = @jakarta.persistence.UniqueConstraint(columnNames = {"trip_id", "request_id"}))
@Entity
public class TripNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "trip_id")
    private Long tripId;

    @jakarta.validation.constraints.NotBlank
    @jakarta.validation.constraints.Size(max = 4000)
    @Column(length = 4000)
    private String note;

    @Column(name = "request_id", length = 36)
    @jakarta.validation.constraints.Pattern(regexp = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
    private String requestId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public TripNote() {
    }

    public TripNote(Long tripId, String note, LocalDateTime createdAt) {
        this.tripId = tripId;
        this.note = note;
        this.createdAt = createdAt;
    }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TripNote tripNote = (TripNote) o;
        return id.equals(tripNote.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "TripNote{id=" + id + ", tripId=" + tripId + "}";
    }
}
