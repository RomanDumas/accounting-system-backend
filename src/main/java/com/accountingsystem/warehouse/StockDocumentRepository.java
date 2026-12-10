package com.accountingsystem.warehouse;

import org.springframework.data.jpa.repository.JpaRepository;

public interface StockDocumentRepository extends JpaRepository<StockDocument, Long> {
}
