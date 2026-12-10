package com.accountingsystem.warehouse.repository;

import com.accountingsystem.warehouse.domain.StockTransfer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockTransferRepository extends JpaRepository<StockTransfer, Long> {
    List<StockTransfer> findAllByOrderByDateTimeDesc();
}
