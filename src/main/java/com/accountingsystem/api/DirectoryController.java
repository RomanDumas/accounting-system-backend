package com.accountingsystem.api;

import com.accountingsystem.api.dto.ApiDtos.ProductDto;
import com.accountingsystem.api.dto.ApiDtos.StoreDto;
import com.accountingsystem.api.dto.ApiDtos.SupplierDto;
import com.accountingsystem.api.dto.DtoMapper;
import com.accountingsystem.warehouse.IWarehouseService;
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
    private final DtoMapper dtoMapper;

    @GetMapping("/stores")
    public List<StoreDto> listStores() {
        return warehouseService.findAllStores().stream().map(dtoMapper::toStoreDto).toList();
    }

    @GetMapping("/suppliers")
    public List<SupplierDto> listSuppliers() {
        return warehouseService.findAllSuppliers().stream().map(dtoMapper::toSupplierDto).toList();
    }

    @GetMapping("/suppliers/{id}/products")
    public List<ProductDto> supplierProducts(@PathVariable Long id) {
        return warehouseService.findProductsBySupplier(id).stream().map(dtoMapper::toProductDto).toList();
    }
}
