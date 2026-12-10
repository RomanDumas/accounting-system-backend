package com.accountingsystem.pos.domain;

import com.accountingsystem.catalog.domain.LooseProduct;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.users.domain.Client;
import com.accountingsystem.users.domain.Employee;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Fiscal sales receipt entity matching UML Receipt class.
 */
@Entity
@Table(name = "receipts")
@Getter
@Setter
@NoArgsConstructor
public class Receipt {

    private static final BigDecimal LOYALTY_DISCOUNT_RATE = new BigDecimal("0.05");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToMany(mappedBy = "receipt", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    private List<ReceiptItem> productList = new ArrayList<>();

    @Column(name = "total_price", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalPrice = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "creating_time", nullable = false)
    private LocalDateTime creatingTime = LocalDateTime.now();

    @Enumerated(EnumType.STRING)
    @Column(name = "receipt_status", nullable = false, length = 50)
    private ReceiptStatus receiptStatus = ReceiptStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cash_register_id")
    private CashRegister cashRegister;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "client_id")
    private Client client;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_type", length = 50)
    private PaymentType paymentType;

    @Column(name = "paid_amount", precision = 19, scale = 2)
    private BigDecimal paidAmount;

    @Column(name = "change_amount", precision = 19, scale = 2)
    private BigDecimal changeAmount;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal discountAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    @Column(name = "fiscal_number")
    private String fiscalNumber;

    public void addProduct(Sellable product) {
        addProduct(product, null, null, null);
    }

    public void addProduct(Sellable product, BigDecimal overrideUnitPrice, String exciseStamp, String itemOptions) {
        if (product == null) {
            throw new IllegalArgumentException("Product must not be null");
        }
        float increment = scanIncrement(product);
        BigDecimal effectivePrice = (overrideUnitPrice != null ? overrideUnitPrice : product.getPrice())
                .setScale(2, RoundingMode.HALF_UP);
        String cleanStamp = (exciseStamp != null && !exciseStamp.isBlank()) ? exciseStamp.trim() : null;
        String cleanOptions = (itemOptions != null && !itemOptions.isBlank()) ? itemOptions.trim() : null;

        // Only merge into an existing line when price, excise stamp, and options match (excise-stamped bottles stay distinct if stamp differs)
        if (cleanStamp == null) {
            for (ReceiptItem existing : productList) {
                if (existing.getProductEntity() != null
                        && Objects.equals(existing.getProductEntity().getId(), product.getId())
                        && existing.getExciseStamp() == null
                        && existing.getUnitPrice().compareTo(effectivePrice) == 0
                        && Objects.equals(existing.getItemOptions(), cleanOptions)) {
                    existing.setQuantity(existing.getQuantity() + increment);
                    existing.recalculateSubtotal();
                    recalculateTotalPrice();
                    return;
                }
            }
        }
        ReceiptItem item = new ReceiptItem(product, increment, effectivePrice, cleanStamp, cleanOptions);
        item.setReceipt(this);
        productList.add(item);
        recalculateTotalPrice();
    }

    /**
     * Quantity added by a single scan: package mass for LooseProduct (kg), otherwise one unit.
     */
    public static float scanIncrement(Sellable product) {
        if (product instanceof LooseProduct loose && loose.getMass() > 0) {
            return loose.getMass();
        }
        return 1.0f;
    }

    public float quantityOf(Long productId) {
        return (float) productList.stream()
                .filter(item -> item.getProductEntity() != null && Objects.equals(item.getProductEntity().getId(), productId))
                .mapToDouble(ReceiptItem::getQuantity)
                .sum();
    }

    public void removeProduct(Sellable product) {
        if (product == null) {
            return;
        }
        productList.removeIf(item -> item.getProductEntity() != null
                && Objects.equals(item.getProductEntity().getId(), product.getId()));
        recalculateTotalPrice();
    }

    public void updateItemQuantity(Product product, float quantity) {
        if (product == null) {
            return;
        }
        if (quantity <= 0) {
            productList.removeIf(item -> item.getProductEntity() != null
                    && Objects.equals(item.getProductEntity().getId(), product.getId()));
        } else {
            for (ReceiptItem item : productList) {
                if (item.getProductEntity() != null && Objects.equals(item.getProductEntity().getId(), product.getId())) {
                    item.setQuantity(quantity);
                    item.recalculateSubtotal();
                    break;
                }
            }
        }
        recalculateTotalPrice();
    }

    public void changeStatus(ReceiptStatus newStatus, Employee employee) {
        this.receiptStatus = newStatus;
        this.employee = employee;
    }

    public BigDecimal recalculateTotalPrice() {
        BigDecimal gross = productList.stream()
                .map(ReceiptItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        if (client != null) {
            this.discountAmount = gross.multiply(LOYALTY_DISCOUNT_RATE).setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal discount = discountAmount != null ? discountAmount : BigDecimal.ZERO;
        BigDecimal net = gross.subtract(discount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        this.totalPrice = net;
        return this.totalPrice;
    }

    public void applyClientDiscount(Client client) {
        this.client = client;
        recalculateTotalPrice();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Receipt receipt)) return false;
        return id != null && Objects.equals(id, receipt.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
