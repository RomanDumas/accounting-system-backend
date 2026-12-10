package com.accountingsystem.warehouse.dto;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.UnitOfMeasure;
import com.accountingsystem.warehouse.domain.*;
import com.accountingsystem.warehouse.dto.WarehouseDtos.*;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Unproxies Hibernate warehouse entities and maps them to REST DTO records.
 */
@Component
public class WarehouseMapper {

    public StoreDto toStoreDto(Store s) {
        return new StoreDto(s.getId(), s.getName(), s.getAddress());
    }

    public StockItemDto toStockItemDto(StockItem item) {
        Product p = (Product) Hibernate.unproxy(item.getProduct());
        UnitOfMeasure uom = p.getUnitOfMeasure() != null ? p.getUnitOfMeasure() : UnitOfMeasure.PCS;
        return new StockItemDto(
                item.getId(),
                p.getId(),
                p.getBarcode(),
                p.getName(),
                uom,
                item.getQuantity(),
                p.getPurchasePrice()
        );
    }

    public InventoryActDto toInventoryActDto(InventoryAct act) {
        List<InventoryLineDto> lines = new ArrayList<>();
        for (Map.Entry<Product, Float> entry : act.getExpectedItems().entrySet()) {
            Product p = (Product) Hibernate.unproxy(entry.getKey());
            UnitOfMeasure uom = p.getUnitOfMeasure() != null ? p.getUnitOfMeasure() : UnitOfMeasure.PCS;
            float expected = entry.getValue() != null ? entry.getValue() : 0f;
            Float actual = act.getActualItems().get(entry.getKey());
            float discrepancy = actual != null ? (expected - actual) : 0f;
            lines.add(new InventoryLineDto(
                    p.getId(),
                    p.getBarcode(),
                    p.getName(),
                    uom,
                    p.getPurchasePrice(),
                    expected,
                    actual,
                    discrepancy
            ));
        }
        return new InventoryActDto(
                act.getId(),
                act.getCategory(),
                act.getStatus(),
                act.getDateTime(),
                act.getAuthor() != null ? act.getAuthor().getName() : null,
                act.getShortageLoss(),
                act.isConfirmedByAdmin(),
                lines
        );
    }

    public WriteOffDto toWriteOffDto(WriteOffDocument doc) {
        return new WriteOffDto(
                doc.getId(),
                doc.getStatus(),
                doc.getDateTime(),
                doc.getAuthor() != null ? doc.getAuthor().getName() : null,
                doc.getReason(),
                doc.getTotalLossCost(),
                doc.getItems().stream().map(this::toStockItemDto).toList()
        );
    }

    public SupplierDto toSupplierDto(Supplier s) {
        List<Long> productIds = s.getSuppliedProducts() != null
                ? s.getSuppliedProducts().stream().map(Product::getId).toList()
                : List.of();
        return new SupplierDto(s.getId(), s.getName(), s.getAddress(), s.getEdrpou(), s.getPhone(), productIds);
    }

    public SupplyOrderDto toSupplyOrderDto(SupplyOrder order) {
        return new SupplyOrderDto(
                order.getId(),
                order.getStatus(),
                order.getTransferStatus(),
                order.getDateTime(),
                order.getExpectedDeliveryDate(),
                order.getAuthor() != null ? order.getAuthor().getName() : null,
                toSupplierDto(order.getSupplier()),
                order.getOrderedItems().stream().map(this::toStockItemDto).toList()
        );
    }

    public StockTransferDto toStockTransferDto(StockTransfer transfer) {
        return new StockTransferDto(
                transfer.getId(),
                transfer.getStatus(),
                transfer.getTransferStatus(),
                transfer.getResolution(),
                transfer.getDateTime(),
                transfer.getAuthor() != null ? transfer.getAuthor().getName() : null,
                transfer.getSourceStoreId(),
                transfer.getTargetStoreId(),
                transfer.getSentItems().stream().map(this::toStockItemDto).toList(),
                transfer.getReceivedItems().stream().map(this::toStockItemDto).toList(),
                transfer.getDiscrepancyList().stream().map(this::toStockItemDto).toList()
        );
    }
}
