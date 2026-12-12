package org.mapnaom.ticketingspringbootapp.repository;

import org.mapnaom.ticketingspringbootapp.entity.Contract;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;

public interface ContractRepository extends JpaRepository<Contract, Long> {
    long countByStatus(org.mapnaom.ticketingspringbootapp.enums.ContractStatus status);
    @Query("select c.id from Contract c where lower(c.code) = lower(:code)")
    Optional<Long> idByCode(String code);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Contract c where c.id = :id")
    Optional<Contract> lockById(long id);

    boolean existsByCustomerId(long id);
}
