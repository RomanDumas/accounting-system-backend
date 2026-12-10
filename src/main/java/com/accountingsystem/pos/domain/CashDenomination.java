package com.accountingsystem.pos.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Cash denomination entry used during cash reconciliation before Z-report.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class CashDenomination {

    private BigDecimal nominal;
    private int count;

    public BigDecimal getTotal() {
        if (nominal == null || count <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return nominal.multiply(BigDecimal.valueOf(count)).setScale(2, RoundingMode.HALF_UP);
    }
}
