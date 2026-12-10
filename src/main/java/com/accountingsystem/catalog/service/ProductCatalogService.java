package com.accountingsystem.catalog.service;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.catalog.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * ProductCatalogModule implementation of {@link IProductCatalog}.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ProductCatalogService implements IProductCatalog {

    private static final Sort CATALOG_ORDER = Sort.by("category", "name");

    private final ProductRepository productRepository;

    @Override
    public Optional<Product> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return productRepository.findById(id).map(ProductCatalogService::unproxy);
    }

    @Override
    public Optional<Product> findByBarcode(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return Optional.empty();
        }
        return productRepository.findByBarcode(barcode.trim()).map(ProductCatalogService::unproxy);
    }

    @Override
    public Optional<Sellable> findSellableByBarcode(String barcode) {
        return findByBarcode(barcode)
                .filter(Sellable.class::isInstance)
                .map(Sellable.class::cast);
    }

    @Override
    public List<Product> findAllProducts() {
        return productRepository.findAll(CATALOG_ORDER);
    }

    @Override
    public List<Sellable> findAllSellables() {
        return productRepository.findAll(CATALOG_ORDER).stream()
                .map(ProductCatalogService::unproxy)
                .filter(Sellable.class::isInstance)
                .map(Sellable.class::cast)
                .toList();
    }

    @Override
    public List<Product> findByCategory(ProductCategory category) {
        return productRepository.findByCategory(category).stream()
                .map(ProductCatalogService::unproxy)
                .sorted((a, b) -> a.getName().compareToIgnoreCase(b.getName()))
                .toList();
    }

    @Override
    public List<Product> findUpdatedSince(LocalDateTime since) {
        return productRepository.findByPriceLastUpdatedAfter(since).stream()
                .map(ProductCatalogService::unproxy)
                .toList();
    }

    @Override
    public List<Product> updatePrices(Map<String, BigDecimal> priceUpdates) {
        List<Product> updated = new ArrayList<>();
        if (priceUpdates == null || priceUpdates.isEmpty()) {
            return updated;
        }
        LocalDateTime now = LocalDateTime.now();
        priceUpdates.forEach((barcode, newPrice) -> {
            if (newPrice == null || newPrice.compareTo(BigDecimal.ZERO) <= 0) {
                log.warn("Price sync: ignored non-positive price for barcode {}", barcode);
                return;
            }
            Optional<Product> found = findByBarcode(barcode);
            if (found.isEmpty()) {
                log.warn("Price sync: unknown barcode {}", barcode);
                return;
            }
            Product product = found.get();
            if (!(product instanceof Sellable)) {
                log.warn("Price sync: barcode {} is not a sellable product", barcode);
                return;
            }
            BigDecimal scaled = newPrice.setScale(2, RoundingMode.HALF_UP);
            if (product.getSellingPrice() == null || product.getSellingPrice().compareTo(scaled) != 0) {
                product.setSellingPrice(scaled);
                product.setPriceLastUpdated(now);
                updated.add(product);
            }
        });
        log.info("Price sync from CentralNetworkServer: {} product(s) updated", updated.size());
        return updated;
    }

    static Product unproxy(Product product) {
        return (Product) Hibernate.unproxy(product);
    }
}
