package com.accountingsystem.warehouse.repository;

import com.accountingsystem.warehouse.domain.InventoryAct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InventoryActRepository extends JpaRepository<InventoryAct, Long> {
    List<InventoryAct> findAllByOrderByDateTimeDesc();
}
