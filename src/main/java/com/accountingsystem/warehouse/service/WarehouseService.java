package com.accountingsystem.warehouse.service;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.FoodServiceProduct;
import com.accountingsystem.catalog.domain.Ingredient;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import com.accountingsystem.warehouse.IInventoryDeduction;
import com.accountingsystem.warehouse.IWarehouseService;
import com.accountingsystem.warehouse.domain.DiscrepancyResolution;
import com.accountingsystem.warehouse.domain.DocumentStatus;
import com.accountingsystem.warehouse.domain.InventoryAct;
import com.accountingsystem.warehouse.domain.StockItem;
import com.accountingsystem.warehouse.domain.StockTransfer;
import com.accountingsystem.warehouse.domain.Store;
import com.accountingsystem.warehouse.domain.Supplier;
import com.accountingsystem.warehouse.domain.SupplyOrder;
import com.accountingsystem.warehouse.domain.TransferStatus;
import com.accountingsystem.warehouse.domain.Warehouse;
import com.accountingsystem.warehouse.domain.WriteOffDocument;
import com.accountingsystem.warehouse.domain.WriteOffReason;
import com.accountingsystem.warehouse.repository.InventoryActRepository;
import com.accountingsystem.warehouse.repository.StockTransferRepository;
import com.accountingsystem.warehouse.repository.StoreRepository;
import com.accountingsystem.warehouse.repository.SupplierRepository;
import com.accountingsystem.warehouse.repository.SupplyOrderRepository;
import com.accountingsystem.warehouse.repository.WarehouseRepository;
import com.accountingsystem.warehouse.repository.WriteOffDocumentRepository;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;

/**
 * WarehouseModule implementation of {@link IWarehouseService} and {@link IInventoryDeduction}.
 */
@Slf4j
@Service
@Transactional
public class WarehouseService implements IWarehouseService, IInventoryDeduction {

    private static final Set<DocumentStatus> OPEN_INVENTORY_STATUSES =
            EnumSet.of(DocumentStatus.DRAFT, DocumentStatus.REJECTED, DocumentStatus.PENDING_APPROVAL);

    private final WarehouseRepository warehouseRepository;
    private final InventoryActRepository inventoryActRepository;
    private final WriteOffDocumentRepository writeOffDocumentRepository;
    private final SupplyOrderRepository supplyOrderRepository;
    private final StockTransferRepository stockTransferRepository;
    private final SupplierRepository supplierRepository;
    private final StoreRepository storeRepository;
    private final IProductCatalog productCatalog;
    private final int storeId;

    @Autowired
    public WarehouseService(WarehouseRepository warehouseRepository,
                            InventoryActRepository inventoryActRepository,
                            WriteOffDocumentRepository writeOffDocumentRepository,
                            SupplyOrderRepository supplyOrderRepository,
                            StockTransferRepository stockTransferRepository,
                            SupplierRepository supplierRepository,
                            StoreRepository storeRepository,
                            IProductCatalog productCatalog,
                            @Value("${accounting.store-id:1}") int storeId) {
        this.warehouseRepository = warehouseRepository;
        this.inventoryActRepository = inventoryActRepository;
        this.writeOffDocumentRepository = writeOffDocumentRepository;
        this.supplyOrderRepository = supplyOrderRepository;
        this.stockTransferRepository = stockTransferRepository;
        this.supplierRepository = supplierRepository;
        this.storeRepository = storeRepository;
        this.productCatalog = productCatalog;
        this.storeId = storeId;
    }

    public WarehouseService(WarehouseRepository warehouseRepository,
                            InventoryActRepository inventoryActRepository,
                            WriteOffDocumentRepository writeOffDocumentRepository,
                            SupplyOrderRepository supplyOrderRepository,
                            StockTransferRepository stockTransferRepository,
                            SupplierRepository supplierRepository,
                            IProductCatalog productCatalog,
                            int storeId) {
        this(warehouseRepository, inventoryActRepository, writeOffDocumentRepository,
                supplyOrderRepository, stockTransferRepository, supplierRepository, null, productCatalog, storeId);
    }

    // =====================================================================
    // Stores directory
    // =====================================================================

    @Override
    public List<Store> findAllStores() {
        return storeRepository == null ? List.of() : storeRepository.findAllByOrderByIdAsc();
    }

    @Override
    public Optional<Store> findStoreById(Integer id) {
        return (storeRepository == null || id == null) ? Optional.empty() : storeRepository.findById(id);
    }

    // =====================================================================
    // Product lookup & IInventoryDeduction (used by POSAndFiscalModule)
    // =====================================================================

    @Override
    public Sellable findProductByBarcode(String barcode) {
        return productCatalog.findSellableByBarcode(barcode)
                .orElseThrow(() -> new NoSuchElementException("Товар зі штрихкодом " + barcode + " не знайдено"));
    }

    @Override
    public int getStoreId() {
        return storeId;
    }

    @Override
    public boolean checkIngredientsAvailability(Product product) {
        return getWarehouse().checkIngredientsAvailability(unproxy(product));
    }

    @Override
    public boolean checkIngredientsAvailability(Product product, float quantity) {
        Product real = unproxy(product);
        if (real instanceof FoodServiceProduct food) {
            return food.checkIngredientsAvailability(quantity);
        }
        return real != null && real.getStockQuantity() >= quantity;
    }

    @Override
    public void deductSoldItems(List<Sellable> productList) {
        getWarehouse().deductSoldItems(productList);
    }

    @Override
    public void deductSoldItem(Sellable product, float quantity) {
        getWarehouse().deductSingleSellable(unproxySellable(product), quantity);
    }

    @Override
    public void restoreSoldItem(Sellable product, float quantity) {
        Sellable real = unproxySellable(product);
        if (real instanceof FoodServiceProduct food) {
            for (Ingredient ingredient : food.getIngredientList()) {
                ingredient.setStockQuantity(ingredient.getStockQuantity() + ingredient.getMass() * quantity);
            }
        } else if (real instanceof Product p) {
            p.setStockQuantity(p.getStockQuantity() + quantity);
        }
    }

    // =====================================================================
    // InventoryAct — Activity Diagram
    // =====================================================================

    @Override
    public InventoryAct initiateInventoryAct(ProductCategory category, Employee author) {
        requireAdmin(author, "Ініціювати інвентаризацію може лише адміністратор");
        if (category == null) {
            throw new IllegalArgumentException("Оберіть категорію для інвентаризації");
        }
        boolean hasOpen = inventoryActRepository.findAll().stream()
                .anyMatch(act -> act.getCategory() == category && OPEN_INVENTORY_STATUSES.contains(act.getStatus()));
        if (hasOpen) {
            throw new IllegalStateException("Для категорії " + category + " вже існує незавершений акт інвентаризації");
        }
        Map<Product, Float> expected = new LinkedHashMap<>();
        for (Product product : productCatalog.findByCategory(category)) {
            if (!(product instanceof FoodServiceProduct)) {
                expected.put(product, product.getStockQuantity());
            }
        }
        if (expected.isEmpty()) {
            throw new IllegalStateException("У категорії " + category + " немає товарів зі складськими залишками");
        }
        InventoryAct act = new InventoryAct();
        act.setCategory(category);
        act.setExpectedItems(expected);
        act.setAuthor(author);
        act.setDateTime(LocalDateTime.now());
        act.setStatus(DocumentStatus.DRAFT);
        act.setWarehouse(getWarehouse());
        return inventoryActRepository.save(act);
    }

    @Override
    public InventoryAct submitInventoryCounts(Long actId, Map<Long, Float> actualQuantitiesByProductId) {
        InventoryAct act = findInventoryAct(actId);
        if (act.getStatus() != DocumentStatus.DRAFT && act.getStatus() != DocumentStatus.REJECTED) {
            throw new IllegalStateException("Фактичні залишки можна вносити лише до нового або відхиленого акту");
        }
        if (actualQuantitiesByProductId == null) {
            throw new IllegalArgumentException("Не передано фактичні кількості");
        }
        Map<Product, Float> actual = new LinkedHashMap<>();
        List<String> missing = new ArrayList<>();
        for (Product product : act.getExpectedItems().keySet()) {
            Float qty = actualQuantitiesByProductId.get(product.getId());
            if (qty == null) {
                missing.add(product.getName());
                continue;
            }
            if (qty < 0) {
                throw new IllegalArgumentException("Фактична кількість не може бути від'ємною: " + product.getName());
            }
            actual.put(product, qty);
        }
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Не внесено фактичну кількість для: " + String.join(", ", missing));
        }
        act.getActualItems().clear();
        act.getActualItems().putAll(actual);
        act.calculateDiscrepancy();
        act.setStatus(DocumentStatus.PENDING_APPROVAL);
        return inventoryActRepository.save(act);
    }

    @Override
    public InventoryAct rejectInventoryAct(Long actId, Employee admin) {
        requireAdmin(admin, "Відхилити акт інвентаризації може лише адміністратор");
        InventoryAct act = findInventoryAct(actId);
        if (act.getStatus() != DocumentStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("Відхилити можна лише акт, що очікує перевірки");
        }
        act.setStatus(DocumentStatus.REJECTED);
        return inventoryActRepository.save(act);
    }

    @Override
    public InventoryAct confirmInventory(InventoryAct act, Employee employee) {
        requireAdmin(employee, "Підтвердити акт інвентаризації може лише адміністратор");
        if (act.getStatus() != DocumentStatus.PENDING_APPROVAL) {
            throw new IllegalStateException("Підтвердити можна лише акт, що очікує перевірки");
        }
        act.confirmAndApply(employee);
        log.info("Inventory act #{} ({}) confirmed, shortage loss {}", act.getId(), act.getCategory(), act.getShortageLoss());
        return inventoryActRepository.save(act);
    }

    @Override
    public InventoryAct findInventoryAct(Long actId) {
        return inventoryActRepository.findById(actId)
                .orElseThrow(() -> new NoSuchElementException("Акт інвентаризації #" + actId + " не знайдено"));
    }

    @Override
    public List<InventoryAct> findAllInventoryActs() {
        return inventoryActRepository.findAllByOrderByDateTimeDesc();
    }

    // =====================================================================
    // WriteOffDocument
    // =====================================================================

    @Override
    public WriteOffDocument createAndApproveWriteOff(WriteOffReason reason, Map<Long, Float> itemQuantitiesByProductId, Employee author) {
        if (reason == null) {
            throw new IllegalArgumentException("Вкажіть причину списання");
        }
        List<StockItem> items = buildStockItems(itemQuantitiesByProductId, true);
        WriteOffDocument document = new WriteOffDocument();
        document.setReason(reason);
        document.setItems(items);
        document.setAuthor(author);
        document.setDateTime(LocalDateTime.now());
        document.setStatus(DocumentStatus.DRAFT);
        document.setWarehouse(getWarehouse());
        document.approveWriteOff();
        return writeOffDocumentRepository.save(document);
    }

    @Override
    public List<WriteOffDocument> findAllWriteOffs() {
        return writeOffDocumentRepository.findAllByOrderByDateTimeDesc();
    }

    // =====================================================================
    // SupplyOrder & Supplier assortment
    // =====================================================================

    @Override
    public SupplyOrder createSupplyOrder(Long supplierId, LocalDate expectedDeliveryDate,
                                         Map<Long, Float> itemQuantitiesByProductId, Employee author) {
        requireAdmin(author, "Формувати замовлення постачальнику може лише адміністратор");
        if (expectedDeliveryDate == null) {
            throw new IllegalArgumentException("Вкажіть очікувану дату доставки (expectedDeliveryDate)");
        }
        if (expectedDeliveryDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Дата доставки (expectedDeliveryDate) не може бути у минулому");
        }
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new NoSuchElementException("Постачальника #" + supplierId + " не знайдено"));

        List<StockItem> orderedItems = buildStockItems(itemQuantitiesByProductId, false);
        for (StockItem item : orderedItems) {
            Product product = item.getProduct();
            if (!supplier.suppliesProduct(product.getId())) {
                throw new IllegalArgumentException("Постачальник «" + supplier.getName()
                        + "» не постачає товар «" + product.getName() + "»");
            }
        }

        SupplyOrder order = new SupplyOrder();
        order.setSupplier(supplier);
        order.setOrderedItems(orderedItems);
        order.setExpectedDeliveryDate(expectedDeliveryDate);
        order.setTransferStatus(TransferStatus.IN_TRANSIT);
        order.setAuthor(author);
        order.setDateTime(LocalDateTime.now());
        order.setStatus(DocumentStatus.APPROVED);
        order.setWarehouse(getWarehouse());
        return supplyOrderRepository.save(order);
    }

    @Override
    public SupplyOrder receiveSupply(Long supplyOrderId) {
        SupplyOrder order = findSupplyOrder(supplyOrderId);
        if (order.getTransferStatus() != TransferStatus.IN_TRANSIT) {
            throw new IllegalStateException("Поставку за замовленням #" + supplyOrderId + " вже оприбутковано");
        }
        order.receiveSupply();
        return supplyOrderRepository.save(order);
    }

    @Override
    public SupplyOrder findSupplyOrder(Long supplyOrderId) {
        return supplyOrderRepository.findById(supplyOrderId)
                .orElseThrow(() -> new NoSuchElementException("Замовлення #" + supplyOrderId + " не знайдено"));
    }

    @Override
    public List<SupplyOrder> findAllSupplyOrders() {
        return supplyOrderRepository.findAllByOrderByDateTimeDesc();
    }

    @Override
    public List<Supplier> findAllSuppliers() {
        return supplierRepository.findAll();
    }

    @Override
    public List<Product> findProductsBySupplier(Long supplierId) {
        Supplier supplier = supplierRepository.findById(supplierId)
                .orElseThrow(() -> new NoSuchElementException("Постачальника #" + supplierId + " не знайдено"));
        return supplier.getSuppliedProducts().stream()
                .map(WarehouseService::unproxy)
                .toList();
    }

    // =====================================================================
    // StockTransfer
    // =====================================================================

    @Override
    public StockTransfer createStockTransfer(int sourceStoreId, int targetStoreId,
                                             Map<Long, Float> sentByProductId, Employee author) {
        requireAdmin(author, "Оформлювати переміщення може лише адміністратор");
        if (sourceStoreId == targetStoreId) {
            throw new IllegalArgumentException("Магазин-відправник і магазин-отримувач мають відрізнятися");
        }
        validateStoresExist(sourceStoreId, targetStoreId);
        if (sourceStoreId != storeId && targetStoreId != storeId) {
            throw new IllegalArgumentException("Переміщення має стосуватися поточного магазину #" + storeId);
        }
        boolean outgoing = sourceStoreId == storeId;
        List<StockItem> sent = buildStockItems(sentByProductId, outgoing);
        if (outgoing) {
            for (StockItem item : sent) {
                Product product = item.getProduct();
                product.setStockQuantity(product.getStockQuantity() - item.getQuantity());
            }
        }
        StockTransfer transfer = new StockTransfer();
        transfer.setSourceStoreId(sourceStoreId);
        transfer.setTargetStoreId(targetStoreId);
        transfer.setSentItems(sent);
        transfer.setTransferStatus(TransferStatus.IN_TRANSIT);
        transfer.setAuthor(author);
        transfer.setDateTime(LocalDateTime.now());
        transfer.setStatus(DocumentStatus.APPROVED);
        transfer.setWarehouse(getWarehouse());
        return stockTransferRepository.save(transfer);
    }

    @Override
    public StockTransfer receiveAndVerifyTransfer(Long transferId, Map<Long, Float> receivedByProductId) {
        StockTransfer transfer = findStockTransfer(transferId);
        if (!transfer.isIncomingFor(storeId)) {
            throw new IllegalStateException("Приймання виконує магазин-отримувач #" + transfer.getTargetStoreId());
        }
        transfer.verifyReceipt(receivedByProductId == null ? Map.of() : receivedByProductId);
        return stockTransferRepository.save(transfer);
    }

    @Override
    public StockTransfer resolveTransferDiscrepancy(Long transferId, Employee admin, DiscrepancyResolution resolution) {
        requireAdmin(admin, "Врегулювати розбіжності може лише адміністратор");
        StockTransfer transfer = findStockTransfer(transferId);
        transfer.resolveDiscrepancy(admin, resolution);
        if (resolution == DiscrepancyResolution.WRITE_OFF_AS_LOSS) {
            List<StockItem> shortage = transfer.getDiscrepancyList().stream()
                    .filter(item -> item.getQuantity() > 0)
                    .map(item -> new StockItem(item.getProduct(), item.getQuantity()))
                    .toList();
            if (!shortage.isEmpty()) {
                WriteOffDocument loss = new WriteOffDocument();
                loss.setReason(WriteOffReason.DAMAGED);
                loss.setItems(new ArrayList<>(shortage));
                loss.setAuthor(admin);
                loss.setDateTime(LocalDateTime.now());
                loss.setStatus(DocumentStatus.DRAFT);
                loss.setWarehouse(getWarehouse());
                loss.approveWriteOff();
                writeOffDocumentRepository.save(loss);
                log.info("Transfer #{} shortage written off as loss: {}", transferId, loss.getTotalLossCost());
            }
        }
        return stockTransferRepository.save(transfer);
    }

    @Override
    public StockTransfer findStockTransfer(Long transferId) {
        return stockTransferRepository.findById(transferId)
                .orElseThrow(() -> new NoSuchElementException("Переміщення #" + transferId + " не знайдено"));
    }

    @Override
    public List<StockTransfer> findAllStockTransfers() {
        return stockTransferRepository.findAllByOrderByDateTimeDesc();
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    private void validateStoresExist(int sourceStoreId, int targetStoreId) {
        if (storeRepository == null) {
            return;
        }
        if (!storeRepository.existsById(sourceStoreId)) {
            throw new NoSuchElementException("Магазин-відправник #" + sourceStoreId + " не існує в довіднику магазинів");
        }
        if (!storeRepository.existsById(targetStoreId)) {
            throw new NoSuchElementException("Магазин-отримувач #" + targetStoreId + " не існує в довіднику магазинів");
        }
    }

    private List<StockItem> buildStockItems(Map<Long, Float> quantitiesByProductId, boolean requireStock) {
        if (quantitiesByProductId == null || quantitiesByProductId.isEmpty()) {
            throw new IllegalArgumentException("Документ повинен містити хоча б одну позицію");
        }
        List<StockItem> items = new ArrayList<>();
        quantitiesByProductId.forEach((productId, qty) -> {
            Product product = productCatalog.findById(productId)
                    .orElseThrow(() -> new NoSuchElementException("Товар #" + productId + " не знайдено"));
            if (product instanceof FoodServiceProduct) {
                throw new IllegalArgumentException("«" + product.getName()
                        + "» готується на місці і не має складських залишків — оперуйте інгредієнтами");
            }
            if (qty == null || qty <= 0) {
                throw new IllegalArgumentException("Кількість для «" + product.getName() + "» має бути більшою за нуль");
            }
            if (requireStock && product.getStockQuantity() < qty) {
                throw new IllegalStateException("Недостатньо залишку «" + product.getName() + "»: є "
                        + product.getStockQuantity() + ", потрібно " + qty);
            }
            items.add(new StockItem(product, qty));
        });
        return items;
    }

    private Warehouse getWarehouse() {
        return warehouseRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Склад магазину не ініціалізовано"));
    }

    private void requireAdmin(Employee employee, String message) {
        if (employee == null || employee.getRole() != EmployeeRole.ADMIN) {
            throw new IllegalStateException(message);
        }
    }

    private static Product unproxy(Product product) {
        return product == null ? null : (Product) Hibernate.unproxy(product);
    }

    private static Sellable unproxySellable(Sellable sellable) {
        return sellable == null ? null : (Sellable) Hibernate.unproxy(sellable);
    }
}
