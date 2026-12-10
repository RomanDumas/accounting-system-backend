package com.accountingsystem.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FoodServiceProductRepository extends JpaRepository<FoodServiceProduct, Long> {
    Optional<FoodServiceProduct> findByBarcode(String barcode);
}
