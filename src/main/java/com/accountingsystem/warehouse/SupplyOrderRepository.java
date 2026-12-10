package com.accountingsystem.warehouse;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplyOrderRepository extends JpaRepository<SupplyOrder, Long> {
    List<SupplyOrder> findAllByOrderByDateTimeDesc();
}
