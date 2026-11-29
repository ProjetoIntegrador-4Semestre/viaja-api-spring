package com.senac.viajaapi;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface LocalRepository extends JpaRepository<Local, Long> {
    boolean existsByCityIdAndNameIgnoreCase(Long cityId, String name);
    List<Local> findByCityIdOrderByIdAsc(Long cityId);
    List<Local> findByCityIdOrderByNameAsc(Long cityId);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from Local p where p.id = :id")
    Optional<Local> findForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
    Optional<Local> findBySourceAndSourceId(LocalSource source, String sourceId);
}
