package com.accountingsystem.pos.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * End-of-shift fiscal Z-Report that resets cash register accumulators.
 */
@Entity
@Table(name = "z_reports")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class ZReport extends FiscalReport {

    public void zeroOutRegister() {
        CashRegister register = getCashRegister();
        if (register != null) {
            BigDecimal zero = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            register.setDayRevenue(zero);
            register.setCurrentCashBalance(zero);
            register.setCurrentCardBalance(zero);
            register.setReceipt(null);
            register.setTerminalState(TerminalState.LOCKED_SHIFT_CLOSED);
        }
    }
}
