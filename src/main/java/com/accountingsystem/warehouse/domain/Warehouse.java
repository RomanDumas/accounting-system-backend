package com.accountingsystem.warehouse.domain;

import com.accountingsystem.catalog.domain.FoodServiceProduct;
import com.accountingsystem.catalog.domain.Ingredient;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.Sellable;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Store warehouse entity managing catalog stock and documents.
 */
@Entity
@Table(name = "warehouses")
@Getter
@Setter
@NoArgsConstructor
public class Warehouse {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToMany(mappedBy = "warehouse", fetch = FetchType.LAZY)
    private List<StockDocument> documents = new ArrayList<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "warehouse_products",
            joinColumns = @JoinColumn(name = "warehouse_id"),
            inverseJoinColumns = @JoinColumn(name = "product_id")
    )
    private List<Product> products = new ArrayList<>();

    public Sellable findProductByBarcode(String barcode) {
        if (barcode == null || products == null) {
            return null;
        }
        return products.stream()
                .filter(p -> barcode.equals(p.getBarcode()) && p instanceof Sellable)
                .map(Sellable.class::cast)
                .findFirst()
                .orElse(null);
    }

    public boolean checkIngredientsAvailability(Product product) {
        if (product instanceof FoodServiceProduct foodServiceProduct) {
            return foodServiceProduct.checkIngredientsAvailability();
        }
        return product != null && product.getStockQuantity() > 0;
    }

    public void deductSoldItems(List<Sellable> productList) {
        if (productList == null) {
            return;
        }
        for (Sellable sellable : productList) {
            deductSingleSellable(sellable, 1.0f);
        }
    }

    public void deductSingleSellable(Sellable sellable, float quantity) {
        if (sellable instanceof FoodServiceProduct foodServiceProduct) {
            for (Ingredient ingredient : foodServiceProduct.getIngredientList()) {
                float required = ingredient.getMass() * quantity;
                float updated = Math.max(0f, ingredient.getStockQuantity() - required);
                ingredient.setStockQuantity(updated);
            }
        } else if (sellable instanceof Product product) {
            float updated = Math.max(0f, product.getStockQuantity() - quantity);
            product.setStockQuantity(updated);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Warehouse warehouse)) return false;
        return id != null && Objects.equals(id, warehouse.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
