package com.accountingsystem.warehouse.repository;

import com.accountingsystem.warehouse.domain.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
}
