package com.accountingsystem.warehouse.dto;

import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.UnitOfMeasure;
import com.accountingsystem.warehouse.domain.DiscrepancyResolution;
import com.accountingsystem.warehouse.domain.DocumentStatus;
import com.accountingsystem.warehouse.domain.TransferStatus;
import com.accountingsystem.warehouse.domain.WriteOffReason;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * REST DTO records for WarehouseModule, Stores, and Suppliers.
 */
public final class WarehouseDtos {

    private WarehouseDtos() {
    }

    public record StoreDto(Integer id, String name, String address) {
    }

    public record StockItemDto(
            Long id,
            Long productId,
            String barcode,
            String productName,
            UnitOfMeasure unitOfMeasure,
            float quantity,
            BigDecimal purchasePrice
    ) {
    }

    public record InventoryLineDto(
            Long productId,
            String barcode,
            String productName,
            UnitOfMeasure unitOfMeasure,
            BigDecimal purchasePrice,
            float expectedQuantity,
            Float actualQuantity,
            float discrepancy
    ) {
    }

    public record InventoryActDto(
            Long id,
            ProductCategory category,
            DocumentStatus status,
            LocalDateTime dateTime,
            String authorName,
            BigDecimal shortageLoss,
            boolean confirmedByAdmin,
            List<InventoryLineDto> lines
    ) {
    }

    public record WriteOffDto(
            Long id,
            DocumentStatus status,
            LocalDateTime dateTime,
            String authorName,
            WriteOffReason reason,
            BigDecimal totalLossCost,
            List<StockItemDto> items
    ) {
    }

    public record SupplierDto(
            Long id,
            String name,
            String address,
            String edrpou,
            String phone,
            List<Long> suppliedProductIds
    ) {
    }

    public record SupplyOrderDto(
            Long id,
            DocumentStatus status,
            TransferStatus transferStatus,
            LocalDateTime dateTime,
            LocalDate expectedDeliveryDate,
            String authorName,
            SupplierDto supplier,
            List<StockItemDto> orderedItems
    ) {
    }

    public record StockTransferDto(
            Long id,
            DocumentStatus status,
            TransferStatus transferStatus,
            DiscrepancyResolution resolution,
            LocalDateTime dateTime,
            String authorName,
            int sourceStoreId,
            int targetStoreId,
            List<StockItemDto> sentItems,
            List<StockItemDto> receivedItems,
            List<StockItemDto> discrepancyList
    ) {
    }

    public record InitiateInventoryRequest(@NotNull ProductCategory category) {
    }

    public record CreateWriteOffRequest(@NotNull WriteOffReason reason, @NotEmpty Map<Long, Float> items) {
    }

    public record CreateSupplyOrderRequest(
            @NotNull Long supplierId,
            @NotNull @FutureOrPresent(message = "Дата доставки не може бути у минулому") LocalDate expectedDeliveryDate,
            @NotEmpty Map<Long, Float> items
    ) {
    }

    public record CreateTransferRequest(int sourceStoreId, int targetStoreId, @NotEmpty Map<Long, Float> sentItems) {
    }

    public record ResolveTransferRequest(@NotNull DiscrepancyResolution resolution) {
    }
}
