package com.accountingsystem.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {
    Optional<Product> findByBarcode(String barcode);

    List<Product> findByCategory(ProductCategory category);

    List<Product> findByPriceLastUpdatedAfter(LocalDateTime since);
}
