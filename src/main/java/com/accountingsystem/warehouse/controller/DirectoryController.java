package com.accountingsystem.warehouse.controller;

import com.accountingsystem.catalog.dto.CatalogDtos.ProductDto;
import com.accountingsystem.catalog.dto.CatalogMapper;
import com.accountingsystem.warehouse.IWarehouseService;
import com.accountingsystem.warehouse.dto.WarehouseDtos.StoreDto;
import com.accountingsystem.warehouse.dto.WarehouseDtos.SupplierDto;
import com.accountingsystem.warehouse.dto.WarehouseMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST endpoints for network Stores directory and Supplier product assortments.
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DirectoryController {

    private final IWarehouseService warehouseService;
    private final WarehouseMapper warehouseMapper;
    private final CatalogMapper catalogMapper;

    @GetMapping("/stores")
    public List<StoreDto> listStores() {
        return warehouseService.findAllStores().stream().map(warehouseMapper::toStoreDto).toList();
    }

    @GetMapping("/suppliers")
    public List<SupplierDto> listSuppliers() {
        return warehouseService.findAllSuppliers().stream().map(warehouseMapper::toSupplierDto).toList();
    }

    @GetMapping("/suppliers/{id}/products")
    public List<ProductDto> supplierProducts(@PathVariable Long id) {
        return warehouseService.findProductsBySupplier(id).stream().map(catalogMapper::toProductDto).toList();
    }
}
