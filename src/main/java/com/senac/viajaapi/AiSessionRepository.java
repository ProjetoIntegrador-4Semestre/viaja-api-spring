package com.senac.viajaapi;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AiSessionRepository extends JpaRepository<AiSession,String>{
    List<AiSession> findByOwnerIdOrderByUpdatedAtDesc(Long ownerId);
    void deleteByOwnerId(Long ownerId);
}
