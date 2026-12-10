package com.accountingsystem.pos.domain;

import com.accountingsystem.catalog.domain.FoodServiceProduct;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.pos.service.POSOperationsService;
import com.accountingsystem.users.ILoyaltyService;
import com.accountingsystem.users.domain.Client;
import com.accountingsystem.users.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Abstract base cash register entity with JOINED inheritance and terminal state machine tracking.
 */
@Entity
@Table(name = "cash_registers")
@Inheritance(strategy = InheritanceType.JOINED)
@Getter
@Setter
@NoArgsConstructor
public abstract class CashRegister {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Long id;

    @Column(name = "day_revenue", nullable = false, precision = 19, scale = 2)
    protected BigDecimal dayRevenue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "current_username")
    protected String currentUser;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "active_receipt_id")
    protected Receipt receipt;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false, length = 50)
    protected RegisterMode mode;

    @Column(name = "current_cash_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal currentCashBalance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "current_card_balance", nullable = false, precision = 19, scale = 2)
    private BigDecimal currentCardBalance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Enumerated(EnumType.STRING)
    @Column(name = "terminal_state", nullable = false, length = 50)
    private TerminalState terminalState = TerminalState.LOCKED_SHIFT_CLOSED;

    public void scanUser(User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must not be null");
        }
        this.currentUser = user.getName();
    }

    public Sellable scanProduct(String barcode) {
        if (receipt == null) {
            throw new IllegalStateException("No active receipt on register");
        }
        return receipt.getProductList().stream()
                .map(ReceiptItem::getProduct)
                .filter(p -> barcode != null && barcode.equals(p.getBarcode()))
                .findFirst()
                .orElse(null);
    }

    public void storno(Sellable product) {
        if (receipt == null) {
            throw new IllegalStateException("No active receipt on register");
        }
        receipt.removeProduct(product);
    }

    public void changeItemQuantity(Product product, float number) {
        if (receipt == null) {
            throw new IllegalStateException("No active receipt on register");
        }
        receipt.updateItemQuantity(product, number);
    }

    public void applyLoyaltyCard(String phoneOrBarcode) {
        // Resolved via ILoyaltyService in POSOperationsService; receipt stores linked Client.
    }

    public void processPayment(PaymentType type, BigDecimal amount) {
        if (receipt == null || receipt.getProductList().isEmpty()) {
            throw new IllegalStateException("Cannot process payment for empty receipt");
        }
        BigDecimal total = receipt.getTotalPrice();
        if (type == PaymentType.CASH) {
            calculateChange(amount, total);
            this.currentCashBalance = this.currentCashBalance.add(total).setScale(2, RoundingMode.HALF_UP);
        } else if (type == PaymentType.CARD) {
            processTerminalTransaction(total);
            this.currentCardBalance = this.currentCardBalance.add(total).setScale(2, RoundingMode.HALF_UP);
        }
        this.dayRevenue = this.dayRevenue.add(total).setScale(2, RoundingMode.HALF_UP);
    }

    public void validateSellable(Sellable product) {
        if (product == null) {
            throw new IllegalArgumentException("Product must not be null");
        }
        if (product instanceof FoodServiceProduct fs) {
            if (!fs.checkIngredientsAvailability()) {
                throw new IllegalStateException("Insufficient ingredients for " + fs.getName());
            }
        } else if (product instanceof Product p && p.getStockQuantity() <= 0) {
            throw new IllegalStateException("Product is out of stock: " + p.getName());
        }
    }

    public void calculateChange(BigDecimal amount, BigDecimal totalPrice) {
        if (amount == null || totalPrice == null || amount.compareTo(totalPrice) < 0) {
            throw new IllegalArgumentException("Insufficient cash tendered");
        }
        if (receipt != null) {
            receipt.setPaidAmount(amount.setScale(2, RoundingMode.HALF_UP));
            receipt.setChangeAmount(amount.subtract(totalPrice).setScale(2, RoundingMode.HALF_UP));
        }
    }

    public void processTerminalTransaction(BigDecimal totalPrice) {
        if (totalPrice == null || totalPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Card transaction amount must be positive");
        }
        if (receipt != null) {
            receipt.setPaidAmount(totalPrice.setScale(2, RoundingMode.HALF_UP));
            receipt.setChangeAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CashRegister that)) return false;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
