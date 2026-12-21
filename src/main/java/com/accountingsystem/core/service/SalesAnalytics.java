package com.accountingsystem.core.service;

import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.UnitOfMeasure;
import com.accountingsystem.pos.domain.PaymentType;
import lombok.Builder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Aggregated sales analytics, per-item sales journal with cashier attribution,
 * and top-selling product summary returned by {@link AccountingSystem#viewAnalytics(DateRange)}.
 */
@Builder
public record SalesAnalytics(
        LocalDateTime start,
        LocalDateTime end,
        int totalReceipts,
        int paidReceipts,
        int unfiscalizedReceipts,
        int returnedReceipts,
        int voidedReceipts,
        int cancelledReceipts,
        BigDecimal totalRevenue,
        BigDecimal cashRevenue,
        BigDecimal cardRevenue,
        BigDecimal averageReceipt,
        Map<ProductCategory, BigDecimal> revenueByCategory,
        List<SalesItemRecord> soldItems,
        List<TopProductSummary> topProducts
) {
    public record SalesItemRecord(
            Long receiptId,
            LocalDateTime soldAt,
            Long productId,
            String barcode,
            String productName,
            ProductCategory category,
            UnitOfMeasure unitOfMeasure,
            float quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal,
            Long employeeId,
            String employeeName,
            PaymentType paymentType,
            String exciseStamp,
            String itemOptions
    ) {
    }

    public record TopProductSummary(
            Long productId,
            String productName,
            ProductCategory category,
            UnitOfMeasure unitOfMeasure,
            float totalQuantity,
            BigDecimal totalRevenue
    ) {
    }
}
