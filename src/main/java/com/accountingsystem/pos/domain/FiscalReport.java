package com.accountingsystem.pos.domain;

import com.accountingsystem.integration.fiscal.IFiscalGateway;
import com.accountingsystem.integration.hardware.ReceiptPrinter;
import com.accountingsystem.pos.service.POSOperationsService;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Base fiscal report entity using JOINED JPA inheritance.
 */
@Entity
@Table(name = "fiscal_reports")
@Inheritance(strategy = InheritanceType.JOINED)
@Getter
@Setter
@NoArgsConstructor
public class FiscalReport {

    private static final BigDecimal VAT_RATE = new BigDecimal("0.20");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "print_date_time", nullable = false)
    private LocalDateTime printDateTime = LocalDateTime.now();

    @Column(name = "total_sales", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalSales = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "cash_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal cashTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "card_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal cardTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "returns_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal returnsTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "tax_total", nullable = false, precision = 19, scale = 2)
    private BigDecimal taxTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cash_register_id")
    private CashRegister cashRegister;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shift_id")
    private Shift shift;

    public void calculateTotals() {
        BigDecimal cash = cashTotal != null ? cashTotal : BigDecimal.ZERO;
        BigDecimal card = cardTotal != null ? cardTotal : BigDecimal.ZERO;
        this.totalSales = cash.add(card).setScale(2, RoundingMode.HALF_UP);
        this.taxTotal = totalSales.multiply(VAT_RATE).divide(BigDecimal.ONE.add(VAT_RATE), 2, RoundingMode.HALF_UP);
    }

    public void printFiscalReceipt() {
        // Rendered to PDF via ReceiptPrinter in POSOperationsService
    }

    public void sendToTaxService() {
        // Sent via IFiscalGateway in POSOperationsService
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FiscalReport that)) return false;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
