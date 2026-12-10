package com.accountingsystem.warehouse.domain;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Inter-store stock transfer document supporting discrepancy verification and resolution.
 */
@Entity
@Table(name = "stock_transfers")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class StockTransfer extends StockDocument {

    @Column(name = "source_store_id", nullable = false)
    private int sourceStoreId;

    @Column(name = "target_store_id", nullable = false)
    private int targetStoreId;

    @ManyToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(
            name = "stock_transfer_sent_items",
            joinColumns = @JoinColumn(name = "transfer_id"),
            inverseJoinColumns = @JoinColumn(name = "stock_item_id")
    )
    private List<StockItem> sentItems = new ArrayList<>();

    @ManyToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(
            name = "stock_transfer_received_items",
            joinColumns = @JoinColumn(name = "transfer_id"),
            inverseJoinColumns = @JoinColumn(name = "stock_item_id")
    )
    private List<StockItem> receivedItems = new ArrayList<>();

    @ManyToMany(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(
            name = "stock_transfer_discrepancy_items",
            joinColumns = @JoinColumn(name = "transfer_id"),
            inverseJoinColumns = @JoinColumn(name = "stock_item_id")
    )
    private List<StockItem> discrepancyList = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "transfer_status", nullable = false, length = 50)
    private TransferStatus transferStatus = TransferStatus.IN_TRANSIT;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution", length = 50)
    private DiscrepancyResolution resolution;

    /**
     * Registers actually received quantities at the target store and compares them with the invoice (sentItems).
     * Without discrepancies the goods are put on stock immediately (VERIFIED);
     * otherwise the shortage list is formed and the transfer awaits resolution (DISCREPANCY_FOUND).
     */
    public void verifyReceipt(Map<Long, Float> receivedByProductId) {
        if (transferStatus != TransferStatus.IN_TRANSIT) {
            throw new IllegalStateException("Transfer has already been verified");
        }
        receivedItems.clear();
        discrepancyList.clear();
        for (StockItem sent : sentItems) {
            Product product = sent.getProduct();
            float received = receivedByProductId.getOrDefault(product.getId(), sent.getQuantity());
            if (received < 0) {
                throw new IllegalArgumentException("Received quantity must not be negative");
            }
            receivedItems.add(new StockItem(product, received));
            float shortage = sent.getQuantity() - received;
            if (Math.abs(shortage) > 0.0001f) {
                discrepancyList.add(new StockItem(product, shortage));
            }
        }
        if (discrepancyList.isEmpty()) {
            addToStock(receivedItems);
            this.transferStatus = TransferStatus.VERIFIED;
            setStatus(DocumentStatus.COMPLETED);
        } else {
            this.transferStatus = TransferStatus.DISCREPANCY_FOUND;
            setStatus(DocumentStatus.PENDING_APPROVAL);
        }
    }

    /**
     * RETURN_TO_SENDER — only actually received goods are put on stock; the shortage stays on the sender's balance.
     * WRITE_OFF_AS_LOSS — goods are put on stock per invoice (sentItems); the shortage is then written off
     * as a loss of the current store (performed by the warehouse service via WriteOffDocument).
     */
    public void resolveDiscrepancy(Employee admin, DiscrepancyResolution resolution) {
        if (admin == null || admin.getRole() != EmployeeRole.ADMIN) {
            throw new IllegalStateException("Only ADMIN can resolve stock transfer discrepancies");
        }
        if (resolution == null) {
            throw new IllegalArgumentException("DiscrepancyResolution must not be null");
        }
        if (transferStatus != TransferStatus.DISCREPANCY_FOUND) {
            throw new IllegalStateException("Transfer has no unresolved discrepancies");
        }
        this.resolution = resolution;
        if (resolution == DiscrepancyResolution.RETURN_TO_SENDER) {
            addToStock(receivedItems);
        } else {
            addToStock(sentItems);
        }
        this.transferStatus = TransferStatus.VERIFIED;
        setStatus(DocumentStatus.COMPLETED);
    }

    private void addToStock(List<StockItem> items) {
        for (StockItem item : items) {
            Product product = item.getProduct();
            if (product != null && item.getQuantity() > 0) {
                product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            }
        }
    }

    public boolean isIncomingFor(int storeId) {
        return Objects.equals(targetStoreId, storeId);
    }
}
