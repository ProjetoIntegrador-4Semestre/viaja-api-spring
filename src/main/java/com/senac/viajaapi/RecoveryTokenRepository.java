package com.senac.viajaapi;
import org.springframework.data.jpa.repository.*;
import java.util.Optional;
public interface RecoveryTokenRepository extends JpaRepository<RecoveryToken,String>{
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select r from RecoveryToken r where r.hash=:hash") Optional<RecoveryToken> lock(@org.springframework.data.repository.query.Param("hash")String hash);
    void deleteByOwnerId(Long ownerId);
}
