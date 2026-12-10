package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.CashOperation;
import com.accountingsystem.pos.domain.CashOperationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CashOperationRepository extends JpaRepository<CashOperation, Long> {
    List<CashOperation> findAllByOrderByCreatedAtDesc();

    List<CashOperation> findByOperationTypeOrderByCreatedAtDesc(CashOperationType operationType);
}
