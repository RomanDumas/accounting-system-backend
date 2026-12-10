package com.accountingsystem.catalog.repository;

import com.accountingsystem.catalog.domain.FoodServiceProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FoodServiceProductRepository extends JpaRepository<FoodServiceProduct, Long> {
    Optional<FoodServiceProduct> findByBarcode(String barcode);
}
