package com.accountingsystem.warehouse.domain;

import com.accountingsystem.catalog.domain.Product;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Warehouse write-off document for expired or damaged stock.
 */
@Entity
@Table(name = "write_off_documents")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class WriteOffDocument extends StockDocument {

    @ManyToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(
            name = "write_off_items",
            joinColumns = @JoinColumn(name = "write_off_id"),
            inverseJoinColumns = @JoinColumn(name = "stock_item_id")
    )
    private List<StockItem> items = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 50)
    private WriteOffReason reason;

    @Column(name = "total_loss_cost", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalLossCost = BigDecimal.ZERO;

    public void approveWriteOff() {
        if (getStatus() == DocumentStatus.APPROVED || getStatus() == DocumentStatus.COMPLETED) {
            return;
        }
        BigDecimal loss = BigDecimal.ZERO;
        for (StockItem item : items) {
            Product product = item.getProduct();
            float qty = item.getQuantity();
            if (product != null && qty > 0) {
                BigDecimal itemLoss = product.getPurchasePrice()
                        .multiply(BigDecimal.valueOf(qty))
                        .setScale(2, RoundingMode.HALF_UP);
                loss = loss.add(itemLoss);
                product.setStockQuantity(Math.max(0f, product.getStockQuantity() - qty));
            }
        }
        this.totalLossCost = loss.setScale(2, RoundingMode.HALF_UP);
        setStatus(DocumentStatus.APPROVED);
    }
}
