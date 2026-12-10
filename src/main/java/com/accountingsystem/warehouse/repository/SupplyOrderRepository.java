package com.accountingsystem.warehouse.repository;

import com.accountingsystem.warehouse.domain.SupplyOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplyOrderRepository extends JpaRepository<SupplyOrder, Long> {
    List<SupplyOrder> findAllByOrderByDateTimeDesc();
}
