package com.accountingsystem.pos.domain;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.Sellable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Receipt line item referencing a Sellable Product entity.
 */
@Entity
@Table(name = "receipt_items")
@Getter
@Setter
@NoArgsConstructor
public class ReceiptItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id", nullable = false)
    private Receipt receipt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "product_id", nullable = false)
    private Product productEntity;

    @Column(name = "quantity", nullable = false)
    private float quantity;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 2)
    private BigDecimal unitPrice = BigDecimal.ZERO;

    @Column(name = "subtotal", nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(name = "excise_stamp", length = 100)
    private String exciseStamp;

    @Column(name = "item_options", length = 255)
    private String itemOptions;

    public ReceiptItem(Sellable product, float quantity) {
        this(product, quantity, null, null, null);
    }

    public ReceiptItem(Sellable product, float quantity, BigDecimal overrideUnitPrice, String exciseStamp, String itemOptions) {
        setProduct(product);
        this.quantity = quantity;
        BigDecimal effectivePrice = overrideUnitPrice != null ? overrideUnitPrice : product.getPrice();
        this.unitPrice = effectivePrice.setScale(2, RoundingMode.HALF_UP);
        this.exciseStamp = (exciseStamp != null && !exciseStamp.isBlank()) ? exciseStamp.trim() : null;
        this.itemOptions = (itemOptions != null && !itemOptions.isBlank()) ? itemOptions.trim() : null;
        recalculateSubtotal();
    }

    public Sellable getProduct() {
        return (Sellable) productEntity;
    }

    public void setProduct(Sellable product) {
        if (!(product instanceof Product p)) {
            throw new IllegalArgumentException("Sellable item must be a Product entity");
        }
        this.productEntity = p;
    }

    public void recalculateSubtotal() {
        if (unitPrice == null) {
            this.subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            return;
        }
        this.subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ReceiptItem that)) return false;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
