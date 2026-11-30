package com.senac.viajaapi;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
public interface AiTurnRepository extends JpaRepository<AiTurn,String>{
    List<AiTurn> findBySessionIdOrderByCreatedAtAsc(String sessionId);
    List<AiTurn> findBySessionIdOrderByCreatedAtDesc(String sessionId,Pageable page);
    long countByOwnerIdAndKindAndQuotaPeriod(Long ownerId,String kind,String quotaPeriod);
    long countByOwnerIdAndCreatedAtAfter(Long ownerId,Instant start);
    void deleteBySessionId(String sessionId);
    void deleteByOwnerId(Long ownerId);
}
