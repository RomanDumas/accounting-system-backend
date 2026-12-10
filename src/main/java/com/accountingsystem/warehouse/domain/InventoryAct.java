package com.accountingsystem.warehouse.domain;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyJoinColumn;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Category-scoped warehouse inventory count act implementing the Activity Diagram lifecycle.
 */
@Entity
@Table(name = "inventory_acts")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class InventoryAct extends StockDocument {

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private ProductCategory category;

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "inventory_expected_items", joinColumns = @JoinColumn(name = "inventory_act_id"))
    @MapKeyJoinColumn(name = "product_id")
    @Column(name = "quantity", nullable = false)
    private Map<Product, Float> expectedItems = new LinkedHashMap<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @CollectionTable(name = "inventory_actual_items", joinColumns = @JoinColumn(name = "inventory_act_id"))
    @MapKeyJoinColumn(name = "product_id")
    @Column(name = "quantity", nullable = false)
    private Map<Product, Float> actualItems = new LinkedHashMap<>();

    @Column(name = "shortage_loss", nullable = false, precision = 19, scale = 2)
    private BigDecimal shortageLoss = BigDecimal.ZERO;

    @Column(name = "is_confirmed_by_admin", nullable = false)
    private boolean isConfirmedByAdmin;

    public BigDecimal calculateDiscrepancy() {
        BigDecimal totalShortageLoss = BigDecimal.ZERO;
        for (Map.Entry<Product, Float> entry : expectedItems.entrySet()) {
            Product product = entry.getKey();
            float expected = entry.getValue() != null ? entry.getValue() : 0f;
            float actual = actualItems.getOrDefault(product, expected);
            float shortage = expected - actual;
            if (shortage > 0 && product.getPurchasePrice() != null) {
                BigDecimal loss = product.getPurchasePrice()
                        .multiply(BigDecimal.valueOf(shortage))
                        .setScale(2, RoundingMode.HALF_UP);
                totalShortageLoss = totalShortageLoss.add(loss);
            }
        }
        this.shortageLoss = totalShortageLoss.setScale(2, RoundingMode.HALF_UP);
        return this.shortageLoss;
    }

    public void confirmAndApply(Employee employee) {
        if (employee == null || employee.getRole() != EmployeeRole.ADMIN) {
            throw new IllegalStateException("Only ADMIN can confirm and apply inventory results");
        }
        calculateDiscrepancy();
        for (Map.Entry<Product, Float> entry : actualItems.entrySet()) {
            Product product = entry.getKey();
            Float actualQty = entry.getValue();
            if (product != null && actualQty != null) {
                product.setStockQuantity(Math.max(0f, actualQty));
            }
        }
        this.isConfirmedByAdmin = true;
        setStatus(DocumentStatus.COMPLETED);
    }
}
