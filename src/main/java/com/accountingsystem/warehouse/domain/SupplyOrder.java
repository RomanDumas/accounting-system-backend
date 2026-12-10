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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Supplier purchase order document supporting goods receipt into warehouse stock.
 */
@Entity
@Table(name = "supply_orders")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class SupplyOrder extends StockDocument {

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @ManyToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(
            name = "supply_order_items",
            joinColumns = @JoinColumn(name = "supply_order_id"),
            inverseJoinColumns = @JoinColumn(name = "stock_item_id")
    )
    private List<StockItem> orderedItems = new ArrayList<>();

    @Column(name = "expected_delivery_date", nullable = false)
    private LocalDate expectedDeliveryDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "transfer_status", nullable = false, length = 50)
    private TransferStatus transferStatus = TransferStatus.IN_TRANSIT;

    public void receiveSupply() {
        if (this.transferStatus == TransferStatus.VERIFIED) {
            return;
        }
        for (StockItem item : orderedItems) {
            Product product = item.getProduct();
            if (product != null && item.getQuantity() > 0) {
                product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            }
        }
        this.transferStatus = TransferStatus.VERIFIED;
        setStatus(DocumentStatus.COMPLETED);
    }
}
