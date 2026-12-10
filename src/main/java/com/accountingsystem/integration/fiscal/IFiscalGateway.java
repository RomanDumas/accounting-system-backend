package com.accountingsystem.integration.fiscal;

import java.math.BigDecimal;

/**
 * Provided interface of TaxServicePRRO (Component Diagram).
 */
public interface IFiscalGateway {

    FiscalResult fiscalizeReceipt(Long receiptId, BigDecimal totalPrice, String paymentType);

    FiscalResult sendFiscalReport(String reportType, Long reportId, BigDecimal totalSales,
                                  BigDecimal cashTotal, BigDecimal cardTotal,
                                  BigDecimal returnsTotal, BigDecimal taxTotal);

    boolean isSimulateFailure();

    void setSimulateFailure(boolean simulateFailure);

    record FiscalResult(boolean success, String fiscalNumber, String message) {
    }
}
