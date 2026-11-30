package com.senac.viajaapi;
import org.springframework.data.jpa.repository.*;
import java.util.Optional;
public interface GoogleAttemptRepository extends JpaRepository<GoogleAttempt,String>{
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select a from GoogleAttempt a where a.pollHash=:hash") Optional<GoogleAttempt> lockPoll(@org.springframework.data.repository.query.Param("hash")String hash);
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select a from GoogleAttempt a where a.stateHash=:hash") Optional<GoogleAttempt> lockState(@org.springframework.data.repository.query.Param("hash")String hash);
    void deleteByOwnerId(Long ownerId);
}
