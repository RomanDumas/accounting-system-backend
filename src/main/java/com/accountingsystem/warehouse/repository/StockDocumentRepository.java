package com.accountingsystem.warehouse.repository;

import com.accountingsystem.warehouse.domain.StockDocument;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockDocumentRepository extends JpaRepository<StockDocument, Long> {
}
