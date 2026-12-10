package com.accountingsystem.warehouse.service;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.RegularProduct;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import com.accountingsystem.warehouse.domain.DiscrepancyResolution;
import com.accountingsystem.warehouse.domain.DocumentStatus;
import com.accountingsystem.warehouse.domain.InventoryAct;
import com.accountingsystem.warehouse.domain.StockItem;
import com.accountingsystem.warehouse.domain.StockTransfer;
import com.accountingsystem.warehouse.domain.TransferStatus;
import com.accountingsystem.warehouse.domain.Warehouse;
import com.accountingsystem.warehouse.domain.WriteOffDocument;
import com.accountingsystem.warehouse.repository.InventoryActRepository;
import com.accountingsystem.warehouse.repository.StockTransferRepository;
import com.accountingsystem.warehouse.repository.SupplierRepository;
import com.accountingsystem.warehouse.repository.SupplyOrderRepository;
import com.accountingsystem.warehouse.repository.WarehouseRepository;
import com.accountingsystem.warehouse.repository.WriteOffDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class WarehouseInventoryAndTransferTest {

    @Mock
    private WarehouseRepository warehouseRepository;
    @Mock
    private InventoryActRepository inventoryActRepository;
    @Mock
    private WriteOffDocumentRepository writeOffDocumentRepository;
    @Mock
    private SupplyOrderRepository supplyOrderRepository;
    @Mock
    private StockTransferRepository stockTransferRepository;
    @Mock
    private SupplierRepository supplierRepository;
    @Mock
    private IProductCatalog productCatalog;

    private WarehouseService warehouseService;
    private Warehouse warehouse;
    private Employee admin;
    private Employee cashier;

    @BeforeEach
    void setUp() {
        warehouseService = new WarehouseService(
                warehouseRepository,
                inventoryActRepository,
                writeOffDocumentRepository,
                supplyOrderRepository,
                stockTransferRepository,
                supplierRepository,
                productCatalog,
                1
        );

        warehouse = new Warehouse();
        warehouse.setId(1L);

        admin = new Employee();
        admin.setId(1L);
        admin.setName("Олександр Адміністратор");
        admin.setRole(EmployeeRole.ADMIN);

        cashier = new Employee();
        cashier.setId(2L);
        cashier.setName("Ірина Касир");
        cashier.setRole(EmployeeRole.CASHIER);

        lenient().when(warehouseRepository.findAll()).thenReturn(List.of(warehouse));
        lenient().when(inventoryActRepository.save(any(InventoryAct.class))).thenAnswer(inv -> {
            InventoryAct act = inv.getArgument(0);
            if (act.getId() == null) {
                act.setId(55L);
            }
            return act;
        });
        lenient().when(stockTransferRepository.save(any(StockTransfer.class))).thenAnswer(inv -> {
            StockTransfer tr = inv.getArgument(0);
            if (tr.getId() == null) {
                tr.setId(88L);
            }
            return tr;
        });
        lenient().when(writeOffDocumentRepository.save(any(WriteOffDocument.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @DisplayName("InventoryAct: повний цикл ініціації, розрахунку нестачі, відхилення на перерахунок та confirmAndApply")
    void fullInventoryActLifecycleOverwritesStockBalances() {
        RegularProduct milk = new RegularProduct();
        milk.setId(10L);
        milk.setBarcode("4820001000011");
        milk.setName("Молоко");
        milk.setCategory(ProductCategory.DAIRY);
        milk.setPurchasePrice(new BigDecimal("30.00"));
        milk.setSellingPrice(new BigDecimal("44.00"));
        milk.setStockQuantity(20f);

        RegularProduct cheese = new RegularProduct();
        cheese.setId(11L);
        cheese.setBarcode("4820001000028");
        cheese.setName("Сир");
        cheese.setCategory(ProductCategory.DAIRY);
        cheese.setPurchasePrice(new BigDecimal("70.00"));
        cheese.setSellingPrice(new BigDecimal("95.00"));
        cheese.setStockQuantity(10f);

        when(inventoryActRepository.findAll()).thenReturn(List.of());
        when(productCatalog.findByCategory(ProductCategory.DAIRY)).thenReturn(List.of(milk, cheese));

        // 1. Initiate act -> expectedItems frozen (milk=20, cheese=10)
        InventoryAct act = warehouseService.initiateInventoryAct(ProductCategory.DAIRY, admin);
        assertEquals(DocumentStatus.DRAFT, act.getStatus());
        assertEquals(20f, act.getExpectedItems().get(milk));
        assertEquals(10f, act.getExpectedItems().get(cheese));

        when(inventoryActRepository.findById(55L)).thenReturn(Optional.of(act));

        // 2. Submit initial count with shortage: milk=17 (-3 * 30 = 90), cheese=9 (-1 * 70 = 70) -> loss = 160.00
        warehouseService.submitInventoryCounts(55L, Map.of(10L, 17f, 11L, 9f));
        assertEquals(DocumentStatus.PENDING_APPROVAL, act.getStatus());
        assertEquals(new BigDecimal("160.00"), act.getShortageLoss());

        // 3. Admin rejects act for shelf recount
        warehouseService.rejectInventoryAct(55L, admin);
        assertEquals(DocumentStatus.REJECTED, act.getStatus());
        assertEquals(20f, milk.getStockQuantity(), "Stock must not change before confirmAndApply");

        // 4. Recount finds 1 extra milk: milk=18 (-2 * 30 = 60), cheese=10 (0) -> loss = 60.00
        warehouseService.submitInventoryCounts(55L, Map.of(10L, 18f, 11L, 10f));
        assertEquals(DocumentStatus.PENDING_APPROVAL, act.getStatus());
        assertEquals(new BigDecimal("60.00"), act.getShortageLoss());

        // 5. Cashier cannot confirm inventory
        assertThrows(IllegalStateException.class, () -> warehouseService.confirmInventory(act, cashier));

        // 6. Admin confirms -> overwrites stock balances and completes act
        warehouseService.confirmInventory(act, admin);
        assertTrue(act.isConfirmedByAdmin());
        assertEquals(DocumentStatus.COMPLETED, act.getStatus());
        assertEquals(18f, milk.getStockQuantity());
        assertEquals(10f, cheese.getStockQuantity());
    }

    @Test
    @DisplayName("StockTransfer: вирішення розбіжностей за стратегіями RETURN_TO_SENDER та WRITE_OFF_AS_LOSS")
    void stockTransferDiscrepancyResolutionStrategies() {
        RegularProduct chips = new RegularProduct();
        chips.setId(40L);
        chips.setBarcode("4820003000015");
        chips.setName("Чіпси");
        chips.setCategory(ProductCategory.SNACKS);
        chips.setPurchasePrice(new BigDecimal("40.00"));
        chips.setSellingPrice(new BigDecimal("55.00"));
        chips.setStockQuantity(10f);

        when(productCatalog.findById(40L)).thenReturn(Optional.of(chips));

        // Strategy A: RETURN_TO_SENDER (sent 12 from store #2 -> store #1, received 9 -> shortage 3)
        StockTransfer trReturn = warehouseService.createStockTransfer(2, 1, Map.of(40L, 12f), admin);
        when(stockTransferRepository.findById(trReturn.getId())).thenReturn(Optional.of(trReturn));

        warehouseService.receiveAndVerifyTransfer(trReturn.getId(), Map.of(40L, 9f));
        assertEquals(TransferStatus.DISCREPANCY_FOUND, trReturn.getTransferStatus());
        assertEquals(1, trReturn.getDiscrepancyList().size());
        assertEquals(3f, trReturn.getDiscrepancyList().get(0).getQuantity(), 0.001f);

        warehouseService.resolveTransferDiscrepancy(trReturn.getId(), admin, DiscrepancyResolution.RETURN_TO_SENDER);
        assertEquals(TransferStatus.VERIFIED, trReturn.getTransferStatus());
        assertEquals(DiscrepancyResolution.RETURN_TO_SENDER, trReturn.getResolution());
        assertEquals(19f, chips.getStockQuantity(), 0.001f); // 10 + 9 actually received
        verify(writeOffDocumentRepository, never()).save(any());

        // Strategy B: WRITE_OFF_AS_LOSS (sent 10 from store #2 -> store #1, received 8 -> shortage 2 * 40.00 = 80.00 loss)
        StockTransfer trLoss = new StockTransfer();
        trLoss.setId(89L);
        trLoss.setSourceStoreId(2);
        trLoss.setTargetStoreId(1);
        trLoss.setSentItems(List.of(new StockItem(chips, 10f)));
        trLoss.setTransferStatus(TransferStatus.IN_TRANSIT);
        trLoss.setStatus(DocumentStatus.APPROVED);
        when(stockTransferRepository.findById(89L)).thenReturn(Optional.of(trLoss));

        warehouseService.receiveAndVerifyTransfer(89L, Map.of(40L, 8f));
        assertEquals(TransferStatus.DISCREPANCY_FOUND, trLoss.getTransferStatus());

        warehouseService.resolveTransferDiscrepancy(89L, admin, DiscrepancyResolution.WRITE_OFF_AS_LOSS);
        assertEquals(TransferStatus.VERIFIED, trLoss.getTransferStatus());
        assertEquals(27f, chips.getStockQuantity(), 0.001f); // 19 + 10 per invoice - 2 written off = 27

        ArgumentCaptor<WriteOffDocument> writeOffCaptor = ArgumentCaptor.forClass(WriteOffDocument.class);
        verify(writeOffDocumentRepository, times(1)).save(writeOffCaptor.capture());
        assertEquals(new BigDecimal("80.00"), writeOffCaptor.getValue().getTotalLossCost());
    }
}
