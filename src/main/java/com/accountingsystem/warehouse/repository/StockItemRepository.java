package com.accountingsystem.warehouse.repository;

import com.accountingsystem.warehouse.domain.StockItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockItemRepository extends JpaRepository<StockItem, Long> {
}
