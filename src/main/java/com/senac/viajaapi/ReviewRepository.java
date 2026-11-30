package com.senac.viajaapi;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    java.util.Optional<Review> findByLocalIdAndUserId(Long localId,Long userId);
    Page<Review> findByLocalId(Long localId, Pageable pageable);
    void deleteByUserId(Long userId);
}
