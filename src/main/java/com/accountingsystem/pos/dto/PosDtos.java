package com.accountingsystem.pos.dto;

import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.UnitOfMeasure;
import com.accountingsystem.pos.domain.CashDenomination;
import com.accountingsystem.pos.domain.PaymentType;
import com.accountingsystem.pos.domain.ReceiptStatus;
import com.accountingsystem.pos.domain.RegisterMode;
import com.accountingsystem.pos.domain.TerminalState;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * REST DTO records for POSAndFiscalModule.
 */
public final class PosDtos {

    private PosDtos() {
    }

    public record ReceiptItemDto(
            Long id,
            Long productId,
            String barcode,
            String productName,
            ProductCategory category,
            UnitOfMeasure unitOfMeasure,
            float quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal,
            String exciseStamp,
            String itemOptions
    ) {
    }

    public record ReceiptDto(
            Long id,
            List<ReceiptItemDto> productList,
            BigDecimal totalPrice,
            BigDecimal discountAmount,
            LocalDateTime creatingTime,
            ReceiptStatus receiptStatus,
            PaymentType paymentType,
            BigDecimal paidAmount,
            BigDecimal changeAmount,
            String fiscalNumber,
            String employeeName,
            String clientName,
            String loyaltyCardBarcode
    ) {
    }

    public record CashRegisterDto(
            Long id,
            RegisterMode mode,
            TerminalState terminalState,
            BigDecimal dayRevenue,
            BigDecimal currentCashBalance,
            BigDecimal currentCardBalance,
            String currentUser,
            ReceiptDto activeReceipt,
            boolean ageApproved,
            String pendingRestrictedBarcode
    ) {
    }

    public record ShiftDto(Long id, Long employeeId, LocalDateTime startDateTime, LocalDateTime endDateTime) {
    }

    public record PosStateDto(
            RegisterMode activeMode,
            CashRegisterDto cashierRegister,
            CashRegisterDto selfServiceRegister,
            ShiftDto activeShift,
            boolean prroSimulateFailure,
            boolean terminalSimulateDecline,
            String lastPrintedFile
    ) {
    }

    public record FiscalReportDto(
            Long id,
            String reportType,
            LocalDateTime printDateTime,
            BigDecimal totalSales,
            BigDecimal cashTotal,
            BigDecimal cardTotal,
            BigDecimal returnsTotal,
            BigDecimal taxTotal,
            Long shiftId
    ) {
    }

    public record FiscalReportResponseDto(FiscalReportDto report, String pdfFileName) {
    }

    public record PaymentResponseDto(ReceiptDto receipt, PosStateDto state, String pdfFileName) {
    }

    public record ZReportCheckDto(boolean canClose, List<ReceiptDto> problematicReceipts) {
    }

    public record SwitchModeRequest(@NotNull RegisterMode mode) {
    }

    public record ModeRequest(RegisterMode mode) {
    }

    public record ScanRequest(
            RegisterMode mode,
            @NotBlank String barcode,
            String exciseStamp,
            BigDecimal selectedExcisePrice,
            List<String> sauces
    ) {
    }

    public record AuthorizeRequest(RegisterMode mode, @NotBlank String badgeBarcode, boolean approveAge, boolean enterCashierMode) {
    }

    public record StornoRequest(RegisterMode mode, @NotNull Long productId) {
    }

    public record QuantityRequest(RegisterMode mode, @NotNull Long productId, float quantity) {
    }

    public record LoyaltyRequest(RegisterMode mode, @NotBlank String phoneOrBarcode) {
    }

    public record PaymentRequest(RegisterMode mode, @NotNull PaymentType paymentType, BigDecimal amount) {
    }

    public record CashMovementRequest(@NotNull @DecimalMin("0.01") BigDecimal amount, String comment) {
    }

    public record ReturnRequest(@NotNull Long receiptId, Map<Long, Float> items, String reason) {
    }

    public record CloseShiftRequest(List<CashDenomination> denominations) {
    }
}
