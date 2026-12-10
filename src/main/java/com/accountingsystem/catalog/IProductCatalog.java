package com.accountingsystem.catalog;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.integration.network.CentralNetworkServer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Provided interface of ProductCatalogModule (Component Diagram).
 */
public interface IProductCatalog {
    Optional<Product> findById(Long id);

    Optional<Product> findByBarcode(String barcode);

    Optional<Sellable> findSellableByBarcode(String barcode);

    List<Product> findAllProducts();

    List<Sellable> findAllSellables();

    List<Product> findByCategory(ProductCategory category);

    List<Product> findUpdatedSince(LocalDateTime since);

    /**
     * Applies centrally synchronized selling prices (barcode -> new price).
     * Local staff cannot change prices manually; this is used only by price sync from CentralNetworkServer.
     *
     * @return products whose price was actually changed
     */
    List<Product> updatePrices(Map<String, BigDecimal> priceUpdates);
}
