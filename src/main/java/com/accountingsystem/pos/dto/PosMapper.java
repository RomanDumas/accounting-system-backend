package com.accountingsystem.pos.dto;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.UnitOfMeasure;
import com.accountingsystem.core.dto.AdminDtos.CashOperationDto;
import com.accountingsystem.pos.domain.*;
import com.accountingsystem.pos.dto.PosDtos.*;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Unproxies Hibernate POS/fiscal entities and maps them to REST DTO records.
 */
@Component
public class PosMapper {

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
}
