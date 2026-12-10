package com.accountingsystem.api.dto;

import com.accountingsystem.api.dto.ApiDtos.*;
import com.accountingsystem.catalog.*;
import com.accountingsystem.pos.*;
import com.accountingsystem.pricetag.PriceTag;
import com.accountingsystem.users.Client;
import com.accountingsystem.users.Employee;
import com.accountingsystem.warehouse.*;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Unproxies Hibernate entities and maps domain graphs to clean REST DTO records.
 */
@Component
public class DtoMapper {

    public EmployeeDto toEmployeeDto(Employee e) {
        return new EmployeeDto(e.getId(), e.getName(), e.getNumber(), e.getUsername(), e.getRole(), e.getBadgeBarcode());
    }

    public ClientDto toClientDto(Client c) {
        return new ClientDto(c.getId(), c.getName(), c.getNumber(), c.getPoints(), c.getLoyaltyCardBarcode());
    }

    public StoreDto toStoreDto(Store s) {
        return new StoreDto(s.getId(), s.getName(), s.getAddress());
    }

    public ProductDto toProductDto(Product raw) {
        Product p = (Product) Hibernate.unproxy(raw);
        Float mass = p instanceof LooseProduct lp ? lp.getMass() : null;
        Integer ingMass = p instanceof Ingredient ing ? ing.getMass() : null;
        String excise = p instanceof AlcoProduct ap ? ap.getExcise() : null;
        Float exciseDuty = p instanceof TobaccoProduct tp ? tp.getExciseDuty() : null;
        Boolean ingAvail = p instanceof FoodServiceProduct fsp ? fsp.checkIngredientsAvailability() : null;
        List<String> ingNames = p instanceof FoodServiceProduct fsp
                ? fsp.getIngredientList().stream().map(Ingredient::getName).toList()
                : List.of();
        List<BigDecimal> excisePrices = p instanceof TobaccoProduct tp
                ? tp.getAvailableExcisePrices()
                : List.of();
        String menuGroup = p instanceof FoodServiceProduct fsp ? fsp.getMenuGroup() : null;
        String itemVariant = p instanceof FoodServiceProduct fsp ? fsp.getItemVariant() : null;
        String portionSize = p instanceof FoodServiceProduct fsp ? fsp.getPortionSize() : null;
        String modifierLabel = p instanceof FoodServiceProduct fsp ? fsp.getModifierLabel() : null;
        UnitOfMeasure uom = p.getUnitOfMeasure() != null ? p.getUnitOfMeasure() : UnitOfMeasure.PCS;
        return new ProductDto(
                p.getId(),
                p.getBarcode(),
                p.getName(),
                p.getCategory(),
                uom,
                p.getClass().getSimpleName(),
                p instanceof Sellable,
                p instanceof AgeRestricted,
                p.getPurchasePrice(),
                p.getSellingPrice(),
                p.getPriceLastUpdated(),
                p.getStockQuantity(),
                mass,
                ingMass,
                excise,
                exciseDuty,
                ingAvail,
                ingNames,
                excisePrices,
                menuGroup,
                itemVariant,
                portionSize,
                modifierLabel
        );
    }

    public ReceiptItemDto toReceiptItemDto(ReceiptItem item) {
        Product p = (Product) Hibernate.unproxy(item.getProductEntity());
        UnitOfMeasure uom = p.getUnitOfMeasure() != null ? p.getUnitOfMeasure() : UnitOfMeasure.PCS;
        return new ReceiptItemDto(
                item.getId(),
                p.getId(),
                p.getBarcode(),
                p.getName(),
                p.getCategory(),
                uom,
                item.getQuantity(),
                item.getUnitPrice(),
                item.getSubtotal(),
                item.getExciseStamp(),
                item.getItemOptions()
        );
    }

    public ReceiptDto toReceiptDto(Receipt r) {
        if (r == null) {
            return null;
        }
        List<ReceiptItemDto> items = r.getProductList().stream().map(this::toReceiptItemDto).toList();
        return new ReceiptDto(
                r.getId(),
                items,
                r.getTotalPrice(),
                r.getDiscountAmount(),
                r.getCreatingTime(),
                r.getReceiptStatus(),
                r.getPaymentType(),
                r.getPaidAmount(),
                r.getChangeAmount(),
                r.getFiscalNumber(),
                r.getEmployee() != null ? r.getEmployee().getName() : null,
                r.getClient() != null ? r.getClient().getName() : null,
                r.getClient() != null ? r.getClient().getLoyaltyCardBarcode() : null
        );
    }

    public CashRegisterDto toCashRegisterDto(CashRegister raw) {
        CashRegister r = (CashRegister) Hibernate.unproxy(raw);
        boolean ageApproved = r instanceof SelfServiceCashRegister s && s.isAgeApproved();
        String pendingBarcode = r instanceof SelfServiceCashRegister s ? s.getPendingRestrictedBarcode() : null;
        return new CashRegisterDto(
                r.getId(),
                r.getMode(),
                r.getTerminalState(),
                r.getDayRevenue(),
                r.getCurrentCashBalance(),
                r.getCurrentCardBalance(),
                r.getCurrentUser(),
                toReceiptDto(r.getReceipt()),
                ageApproved,
                pendingBarcode
        );
    }

    public ShiftDto toShiftDto(Shift shift) {
        if (shift == null) {
            return null;
        }
        return new ShiftDto(shift.getId(), shift.getEmployeeId(), shift.getStartDateTime(), shift.getEndDateTime());
    }

    public FiscalReportDto toFiscalReportDto(FiscalReport raw) {
        FiscalReport r = (FiscalReport) Hibernate.unproxy(raw);
        return new FiscalReportDto(
                r.getId(),
                r instanceof ZReport ? "Z_REPORT" : "X_REPORT",
                r.getPrintDateTime(),
                r.getTotalSales(),
                r.getCashTotal(),
                r.getCardTotal(),
                r.getReturnsTotal(),
                r.getTaxTotal(),
                r.getShift() != null ? r.getShift().getId() : null
        );
    }

    public CashOperationDto toCashOperationDto(CashOperation op, BigDecimal currentCashBalance) {
        return new CashOperationDto(
                op.getId(),
                op.getOperationType(),
                op.getAmount(),
                op.getExpectedAmount(),
                op.getDiscrepancy(),
                currentCashBalance,
                op.getComment(),
                op.getCreatedAt(),
                op.getEmployee() != null ? op.getEmployee().getName() : null,
                op.getShift() != null ? op.getShift().getId() : null
        );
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

    public PriceTagDto toPriceTagDto(PriceTag tag) {
        return new PriceTagDto(
                tag.getId(),
                tag.getName(),
                tag.getBarcode(),
                tag.getCreatingDate(),
                tag.getPrice(),
                tag.getTagSize(),
                tag.isMorningReprint()
        );
    }
}
