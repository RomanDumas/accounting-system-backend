package com.accountingsystem.api.dto;

import com.accountingsystem.catalog.ProductCategory;
import com.accountingsystem.catalog.UnitOfMeasure;
import com.accountingsystem.pos.*;
import com.accountingsystem.pricetag.TagSize;
import com.accountingsystem.users.EmployeeRole;
import com.accountingsystem.warehouse.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Shared REST DTO records for AccountingSystem API endpoints.
 */
public final class ApiDtos {

    private ApiDtos() {
    }

    // ---------- Auth & Loyalty ----------
    public record EmployeeDto(Long id, String name, String number, String username, EmployeeRole role, String badgeBarcode) {
    }

    public record ClientDto(Long id, String name, String number, int points, String loyaltyCardBarcode) {
    }

    public record RegisterClientRequest(String name, @NotBlank String phone) {
    }

    // ---------- Catalog ----------
    public record ProductDto(
            Long id,
            String barcode,
            String name,
            ProductCategory category,
            UnitOfMeasure unitOfMeasure,
            String productType,
            boolean sellable,
            boolean ageRestricted,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice,
            LocalDateTime priceLastUpdated,
            float stockQuantity,
            Float mass,
            Integer ingredientMass,
            String excise,
            Float exciseDuty,
            Boolean ingredientsAvailable,
            List<String> ingredientNames,
            List<BigDecimal> availableExcisePrices,
            String menuGroup,
            String itemVariant,
            String portionSize,
            String modifierLabel
    ) {
    }

    // ---------- POS & Fiscal ----------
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

    public record CashOperationDto(
            Long id,
            CashOperationType operationType,
            BigDecimal amount,
            BigDecimal expectedAmount,
            BigDecimal discrepancy,
            BigDecimal currentCashBalance,
            String comment,
            LocalDateTime createdAt,
            String employeeName,
            Long shiftId
    ) {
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

    public record EncashmentRequest(List<CashDenomination> denominations, BigDecimal manualAmount, String comment) {
    }

    public record CloseShiftRequest(List<CashDenomination> denominations) {
    }

    public record EditShiftTimeRequest(@NotNull LocalDateTime startDateTime, LocalDateTime endDateTime) {
    }

    public record OverrideReceiptStatusRequest(@NotNull ReceiptStatus status) {
    }

    public record ToggleRequest(boolean enabled) {
    }

    // ---------- Warehouse, Stores & Suppliers ----------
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

    // ---------- Price Tags ----------
    public record PriceTagDto(
            Long id,
            String name,
            String barcode,
            LocalDate creatingDate,
            BigDecimal price,
            TagSize tagSize,
            boolean morningReprint
    ) {
    }

    public record PriceTagPrintResponseDto(List<PriceTagDto> tags, String fileName, List<String> fileNames) {
    }

    public record PrintCustomTagsRequest(@NotEmpty List<Long> productIds) {
    }
}
