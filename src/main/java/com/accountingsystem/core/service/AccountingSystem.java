package com.accountingsystem.core.service;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.UnitOfMeasure;
import com.accountingsystem.core.IPriceSyncReceiver;
import com.accountingsystem.pos.IPOSOperations;
import com.accountingsystem.pos.domain.CashDenomination;
import com.accountingsystem.pos.domain.CashRegister;
import com.accountingsystem.pos.domain.PaymentType;
import com.accountingsystem.pos.domain.Receipt;
import com.accountingsystem.pos.domain.ReceiptItem;
import com.accountingsystem.pos.domain.ReceiptStatus;
import com.accountingsystem.pos.domain.RegisterMode;
import com.accountingsystem.pos.domain.Shift;
import com.accountingsystem.pricetag.IPriceTagService;
import com.accountingsystem.pricetag.domain.PriceTag;
import com.accountingsystem.users.ILoyaltyService;
import com.accountingsystem.users.IUserAccess;
import com.accountingsystem.users.domain.Client;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import com.accountingsystem.users.domain.User;
import com.accountingsystem.warehouse.IWarehouseService;
import com.accountingsystem.warehouse.domain.DiscrepancyResolution;
import com.accountingsystem.warehouse.domain.InventoryAct;
import com.accountingsystem.warehouse.domain.StockTransfer;
import com.accountingsystem.warehouse.domain.TransferStatus;
import com.accountingsystem.warehouse.domain.Warehouse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * CoreOrchestrator component matching UML AccountingSystem class.
 * Implements {@link IPriceSyncReceiver} and coordinates POS, Warehouse, User/Loyalty, Catalog, and PriceTag modules.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class AccountingSystem implements IPriceSyncReceiver {

    private final IPOSOperations posOperations;
    private final IUserAccess userAccess;
    private final ILoyaltyService loyaltyService;
    private final IWarehouseService warehouseService;
    private final IPriceTagService priceTagService;
    private final IProductCatalog productCatalog;

    public void approveStockTransfer(Employee employee) {
        if (employee == null || !userAccess.hasRole(employee, EmployeeRole.ADMIN)) {
            throw new IllegalStateException("Підтверджувати переміщення може лише адміністратор");
        }
        List<StockTransfer> inTransit = warehouseService.findAllStockTransfers().stream()
                .filter(t -> t.getTransferStatus() == TransferStatus.IN_TRANSIT)
                .toList();
        for (StockTransfer transfer : inTransit) {
            warehouseService.receiveAndVerifyTransfer(transfer.getId(), Map.of());
        }
    }

    public StockTransfer approveStockTransfer(Long transferId, Employee employee, Map<Long, Float> receivedByProductId) {
        if (employee == null || !userAccess.hasRole(employee, EmployeeRole.ADMIN)) {
            throw new IllegalStateException("Підтверджувати переміщення може лише адміністратор");
        }
        return warehouseService.receiveAndVerifyTransfer(transferId, receivedByProductId);
    }

    public IPOSOperations.CashReconciliation reconcileCash(List<CashDenomination> denominations) {
        return posOperations.reconcileCashDetailed(denominations);
    }

    public void chooseCashRegister() {
        RegisterMode next = posOperations.getActiveMode() == RegisterMode.CASHIER_MODE
                ? RegisterMode.SELF_SERVICE_MODE
                : RegisterMode.CASHIER_MODE;
        posOperations.switchMode(next);
    }

    public CashRegister chooseCashRegister(RegisterMode mode) {
        return posOperations.switchMode(mode);
    }

    public List<Receipt> checkReceipts() {
        return posOperations.checkReceipts();
    }

    public Shift editShiftTime(Shift shift, LocalDateTime newStart, LocalDateTime newEnd) {
        if (shift == null || shift.getId() == null) {
            throw new IllegalArgumentException("Зміна не вказана");
        }
        return posOperations.editShiftTime(shift.getId(), newStart, newEnd);
    }

    public Receipt overrideReceiptStatus(Receipt receipt, ReceiptStatus status, Employee employee) {
        if (receipt == null || receipt.getId() == null) {
            throw new IllegalArgumentException("Чек не вказаний");
        }
        return posOperations.overrideReceiptStatus(receipt.getId(), status, employee);
    }

    public InventoryAct confirmInventory(InventoryAct act, Employee employee) {
        return warehouseService.confirmInventory(act, employee);
    }

    public SalesAnalytics viewAnalytics(DateRange period) {
        return viewAnalytics(period, null, null, null);
    }

    public SalesAnalytics viewAnalytics(DateRange period, Long employeeId, ProductCategory categoryFilter, String search) {
        LocalDateTime start = period != null && period.start() != null
                ? period.start()
                : LocalDateTime.now().minusDays(30);
        LocalDateTime end = period != null && period.end() != null
                ? period.end()
                : LocalDateTime.now();
        String query = search != null ? search.trim().toLowerCase(Locale.ROOT) : "";

        List<Receipt> receipts = posOperations.checkReceipts().stream()
                .filter(r -> r.getCreatingTime() != null
                        && !r.getCreatingTime().isBefore(start)
                        && !r.getCreatingTime().isAfter(end))
                .filter(r -> employeeId == null
                        || (r.getEmployee() != null && Objects.equals(r.getEmployee().getId(), employeeId)))
                .toList();

        int paid = 0;
        int unfiscalized = 0;
        int returned = 0;
        int voided = 0;
        int cancelled = 0;
        BigDecimal totalRevenue = BigDecimal.ZERO;
        BigDecimal cashRevenue = BigDecimal.ZERO;
        BigDecimal cardRevenue = BigDecimal.ZERO;
        Map<ProductCategory, BigDecimal> byCategory = new EnumMap<>(ProductCategory.class);
        for (ProductCategory cat : ProductCategory.values()) {
            byCategory.put(cat, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }

        List<SalesAnalytics.SalesItemRecord> soldItems = new ArrayList<>();
        Map<Long, SalesAnalytics.TopProductSummary> topMap = new LinkedHashMap<>();

        for (Receipt r : receipts) {
            switch (r.getReceiptStatus()) {
                case PAID -> paid++;
                case UNFISCALIZED_SUCCESS -> unfiscalized++;
                case RETURNED -> returned++;
                case VOIDED -> voided++;
                case CANCELLED -> cancelled++;
                default -> { }
            }
            if (r.getReceiptStatus() == ReceiptStatus.PAID
                    || r.getReceiptStatus() == ReceiptStatus.UNFISCALIZED_SUCCESS) {
                BigDecimal amount = r.getTotalPrice() != null ? r.getTotalPrice() : BigDecimal.ZERO;
                totalRevenue = totalRevenue.add(amount);
                if (r.getPaymentType() == PaymentType.CARD) {
                    cardRevenue = cardRevenue.add(amount);
                } else {
                    cashRevenue = cashRevenue.add(amount);
                }

                Long empId = r.getEmployee() != null ? r.getEmployee().getId() : null;
                String empName = r.getEmployee() != null ? r.getEmployee().getName() : "—";

                for (ReceiptItem item : r.getProductList()) {
                    Product p = (Product) Hibernate.unproxy(item.getProductEntity());
                    if (p == null) {
                        continue;
                    }
                    if (p.getCategory() != null) {
                        BigDecimal current = byCategory.getOrDefault(p.getCategory(), BigDecimal.ZERO);
                        byCategory.put(p.getCategory(), current.add(item.getSubtotal()).setScale(2, RoundingMode.HALF_UP));
                    }
                    if (categoryFilter != null && p.getCategory() != categoryFilter) {
                        continue;
                    }
                    if (!query.isEmpty()) {
                        String hay = (p.getName() + " " + p.getBarcode() + " " + empName).toLowerCase(Locale.ROOT);
                        if (!hay.contains(query)) {
                            continue;
                        }
                    }
                    UnitOfMeasure uom = p.getUnitOfMeasure() != null ? p.getUnitOfMeasure() : UnitOfMeasure.PCS;
                    soldItems.add(new SalesAnalytics.SalesItemRecord(
                            r.getId(),
                            r.getCreatingTime(),
                            p.getId(),
                            p.getBarcode(),
                            p.getName(),
                            p.getCategory(),
                            uom,
                            item.getQuantity(),
                            item.getUnitPrice(),
                            item.getSubtotal(),
                            empId,
                            empName,
                            r.getPaymentType(),
                            item.getExciseStamp(),
                            item.getItemOptions()
                    ));
                    SalesAnalytics.TopProductSummary existing = topMap.get(p.getId());
                    if (existing == null) {
                        topMap.put(p.getId(), new SalesAnalytics.TopProductSummary(
                                p.getId(),
                                p.getName(),
                                p.getCategory(),
                                uom,
                                item.getQuantity(),
                                item.getSubtotal().setScale(2, RoundingMode.HALF_UP)
                        ));
                    } else {
                        topMap.put(p.getId(), new SalesAnalytics.TopProductSummary(
                                p.getId(),
                                p.getName(),
                                p.getCategory(),
                                uom,
                                existing.totalQuantity() + item.getQuantity(),
                                existing.totalRevenue().add(item.getSubtotal()).setScale(2, RoundingMode.HALF_UP)
                        ));
                    }
                }
            }
        }

        List<SalesAnalytics.TopProductSummary> topProducts = topMap.values().stream()
                .sorted(Comparator.comparing(SalesAnalytics.TopProductSummary::totalRevenue).reversed())
                .toList();

        int completedCount = paid + unfiscalized;
        BigDecimal average = completedCount > 0
                ? totalRevenue.divide(BigDecimal.valueOf(completedCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        return SalesAnalytics.builder()
                .start(start)
                .end(end)
                .totalReceipts(receipts.size())
                .paidReceipts(paid)
                .unfiscalizedReceipts(unfiscalized)
                .returnedReceipts(returned)
                .voidedReceipts(voided)
                .cancelledReceipts(cancelled)
                .totalRevenue(totalRevenue.setScale(2, RoundingMode.HALF_UP))
                .cashRevenue(cashRevenue.setScale(2, RoundingMode.HALF_UP))
                .cardRevenue(cardRevenue.setScale(2, RoundingMode.HALF_UP))
                .averageReceipt(average)
                .revenueByCategory(byCategory)
                .soldItems(soldItems)
                .topProducts(topProducts)
                .build();
    }

    public Shift openShift(Shift shift) {
        if (shift == null || shift.getEmployeeId() == null) {
            throw new IllegalArgumentException("Вкажіть працівника для відкриття зміни");
        }
        Employee employee = userAccess.findEmployeeById(shift.getEmployeeId())
                .orElseThrow(() -> new NoSuchElementException("Працівника #" + shift.getEmployeeId() + " не знайдено"));
        return posOperations.openShift(employee);
    }

    public Shift openShift(Employee employee) {
        return posOperations.openShift(employee);
    }

    public Shift closeShift(Shift shift) {
        return closeShift(shift, List.of());
    }

    public Shift closeShift(Shift shift, List<CashDenomination> denominations) {
        if (shift == null || shift.getId() == null) {
            throw new IllegalArgumentException("Вкажіть зміну для закриття");
        }
        return posOperations.closeShift(shift.getId(), denominations);
    }

    @Override
    public void syncPricesFromCentralServer(Map<String, BigDecimal> priceUpdates) {
        List<Product> updated = productCatalog.updatePrices(priceUpdates);
        if (!updated.isEmpty()) {
            log.info("AccountingSystem synchronized {} price(s); available for morning reprint via PriceTagService ({} pending)",
                    updated.size(), priceTagService.getOvernightPriceChanges().size());
        }
    }

    public Client findClientByLoyalty(String phoneOrBarcode) {
        return loyaltyService.findClientByLoyalty(phoneOrBarcode)
                .orElseThrow(() -> new NoSuchElementException("Клієнта лояльності '" + phoneOrBarcode + "' не знайдено"));
    }

    public void registerCompletedSale(Receipt receipt) {
        if (receipt == null) {
            return;
        }
        log.info("AccountingSystem registered completed sale: receipt #{}, status={}, total={}",
                receipt.getId(), receipt.getReceiptStatus(), receipt.getTotalPrice());
    }

    public StockTransfer resolveDiscrepancy(Long transferId, Employee admin, DiscrepancyResolution resolution) {
        return warehouseService.resolveTransferDiscrepancy(transferId, admin, resolution);
    }
}
