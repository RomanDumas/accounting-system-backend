package com.accountingsystem.warehouse;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.warehouse.domain.DiscrepancyResolution;
import com.accountingsystem.warehouse.domain.InventoryAct;
import com.accountingsystem.warehouse.domain.StockTransfer;
import com.accountingsystem.warehouse.domain.Store;
import com.accountingsystem.warehouse.domain.Supplier;
import com.accountingsystem.warehouse.domain.SupplyOrder;
import com.accountingsystem.warehouse.domain.WriteOffDocument;
import com.accountingsystem.warehouse.domain.WriteOffReason;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Provided interface of WarehouseModule for inventory, transfers, supplies, write-offs, suppliers, and stores.
 */
public interface IWarehouseService {
    Sellable findProductByBarcode(String barcode);

    int getStoreId();

    // ----- Stores directory -----
    List<Store> findAllStores();

    Optional<Store> findStoreById(Integer id);

    // ----- InventoryAct (Activity Diagram) -----
    InventoryAct initiateInventoryAct(ProductCategory category, Employee author);

    InventoryAct submitInventoryCounts(Long actId, Map<Long, Float> actualQuantitiesByProductId);

    InventoryAct rejectInventoryAct(Long actId, Employee admin);

    InventoryAct confirmInventory(InventoryAct act, Employee employee);

    InventoryAct findInventoryAct(Long actId);

    List<InventoryAct> findAllInventoryActs();

    // ----- WriteOffDocument -----
    WriteOffDocument createAndApproveWriteOff(WriteOffReason reason, Map<Long, Float> itemQuantitiesByProductId, Employee author);

    List<WriteOffDocument> findAllWriteOffs();

    // ----- SupplyOrder & Supplier -----
    SupplyOrder createSupplyOrder(Long supplierId, LocalDate expectedDeliveryDate, Map<Long, Float> itemQuantitiesByProductId, Employee author);

    SupplyOrder receiveSupply(Long supplyOrderId);

    SupplyOrder findSupplyOrder(Long supplyOrderId);

    List<SupplyOrder> findAllSupplyOrders();

    List<Supplier> findAllSuppliers();

    List<Product> findProductsBySupplier(Long supplierId);

    // ----- StockTransfer -----
    StockTransfer createStockTransfer(int sourceStoreId, int targetStoreId, Map<Long, Float> sentByProductId, Employee author);

    StockTransfer receiveAndVerifyTransfer(Long transferId, Map<Long, Float> receivedByProductId);

    StockTransfer resolveTransferDiscrepancy(Long transferId, Employee admin, DiscrepancyResolution resolution);

    StockTransfer findStockTransfer(Long transferId);

    List<StockTransfer> findAllStockTransfers();
}
