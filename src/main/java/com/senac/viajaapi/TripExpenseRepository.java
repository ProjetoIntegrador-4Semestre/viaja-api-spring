package com.senac.viajaapi;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface TripExpenseRepository extends JpaRepository<TripExpense, String> {
    List<TripExpense> findByTripIdOrderByExpenseDateDescCreatedAtDescIdAsc(Long tripId);
    void deleteByTripId(Long tripId);
}
