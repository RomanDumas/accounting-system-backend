package com.accountingsystem.integration.fiscal;

import com.accountingsystem.pos.domain.ReceiptStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Adapter for TaxServicePRRO (Fiscal Cloud Gateway) with network failure simulation
 * to verify ReceiptStatus.UNFISCALIZED_SUCCESS handling.
 */
@Slf4j
@Service
public class TaxServicePRRO implements IFiscalGateway {

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final AtomicBoolean simulateFailure;

    public TaxServicePRRO(@Value("${accounting.prro.simulate-failure:false}") boolean simulateFailure) {
        this.simulateFailure = new AtomicBoolean(simulateFailure);
    }

    @Override
    public FiscalResult fiscalizeReceipt(Long receiptId, BigDecimal totalPrice, String paymentType) {
        if (simulateFailure.get()) {
            log.warn("TaxServicePRRO connection failure simulated for receipt #{}", receiptId);
            return new FiscalResult(false, null, "PRRO network failure (simulated)");
        }
        String fiscalNumber = "PRRO-" + LocalDateTime.now().format(TS_FORMAT) + "-" + receiptId;
        log.info("TaxServicePRRO fiscalized receipt #{} -> {} (total={}, payment={})",
                receiptId, fiscalNumber, totalPrice, paymentType);
        return new FiscalResult(true, fiscalNumber, "Fiscalized");
    }

    @Override
    public FiscalResult sendFiscalReport(String reportType, Long reportId, BigDecimal totalSales,
                                          BigDecimal cashTotal, BigDecimal cardTotal,
                                          BigDecimal returnsTotal, BigDecimal taxTotal) {
        if (simulateFailure.get()) {
            log.warn("TaxServicePRRO connection failure simulated for {} #{}", reportType, reportId);
            return new FiscalResult(false, null, "PRRO network failure (simulated)");
        }
        String fiscalNumber = "PRRO-REP-" + reportType + "-" + reportId;
        log.info("TaxServicePRRO accepted {} #{}: totalSales={}, cash={}, card={}, returns={}, tax={}",
                reportType, reportId, totalSales, cashTotal, cardTotal, returnsTotal, taxTotal);
        return new FiscalResult(true, fiscalNumber, "Sent");
    }

    @Override
    public boolean isSimulateFailure() {
        return simulateFailure.get();
    }

    @Override
    public void setSimulateFailure(boolean simulateFailure) {
        this.simulateFailure.set(simulateFailure);
        log.info("TaxServicePRRO simulateFailure set to {}", simulateFailure);
    }
}
