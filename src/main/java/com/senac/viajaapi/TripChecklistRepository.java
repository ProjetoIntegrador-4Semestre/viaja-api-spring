package com.senac.viajaapi;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface TripChecklistRepository extends JpaRepository<TripChecklistItem, String> {
    List<TripChecklistItem> findByTripIdOrderByCreatedAtAscIdAsc(Long tripId);
    void deleteByTripId(Long tripId);
}
