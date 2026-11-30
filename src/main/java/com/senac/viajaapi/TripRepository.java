package com.senac.viajaapi;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TripRepository extends JpaRepository<Trip, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select t from Trip t where t.id = :id")
    java.util.Optional<Trip> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

    Page<Trip> findByUserId(Long userId, Pageable pageable);

    java.util.Optional<Trip> findByUserIdAndClientRequestId(Long userId, String clientRequestId);
    java.util.List<Trip> findAllByUserId(Long userId);
}
