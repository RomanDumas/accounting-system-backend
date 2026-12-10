package com.accountingsystem.pos.domain;

import com.accountingsystem.catalog.domain.AgeRestricted;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Self-service checkout register enforcing card-only payments and 18+ employee approval.
 */
@Entity
@Table(name = "self_service_cash_registers")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class SelfServiceCashRegister extends CashRegister {

    @Column(name = "age_approved", nullable = false)
    private boolean ageApproved;

    @Column(name = "pending_restricted_barcode")
    private String pendingRestrictedBarcode;

    @Override
    public void scanUser(User user) {
        super.scanUser(user);
        if (user instanceof Employee) {
            this.ageApproved = true;
        }
    }

    @Override
    public void validateSellable(Sellable product) {
        super.validateSellable(product);
        if (product instanceof AgeRestricted && !ageApproved) {
            this.pendingRestrictedBarcode = product.getBarcode();
            setTerminalState(TerminalState.WAITING_18_PLUS_APPROVAL);
            throw new IllegalStateException("18+ employee approval required for product: " + product.getName());
        }
    }

    @Override
    public void processPayment(PaymentType type, BigDecimal amount) {
        if (type == PaymentType.CASH) {
            throw new IllegalStateException("Cash payment is prohibited on SelfServiceCashRegister");
        }
        super.processPayment(type, amount);
    }
}
