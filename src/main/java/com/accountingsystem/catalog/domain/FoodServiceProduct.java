package com.accountingsystem.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Prepared fast-food product composed of warehouse ingredients.
 */
@Entity
@Table(name = "food_service_products")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class FoodServiceProduct extends Product implements Sellable {

    @ManyToMany(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(
            name = "food_service_ingredients",
            joinColumns = @JoinColumn(name = "food_service_product_id"),
            inverseJoinColumns = @JoinColumn(name = "ingredient_id")
    )
    private List<Ingredient> ingredientList = new ArrayList<>();

    @Column(name = "menu_group", length = 50)
    private String menuGroup;

    @Column(name = "item_variant", length = 100)
    private String itemVariant;

    @Column(name = "portion_size", length = 20)
    private String portionSize;

    @Column(name = "modifier_label", length = 100)
    private String modifierLabel;

    public boolean checkIngredientsAvailability() {
        return checkIngredientsAvailability(1.0f);
    }

    /**
     * Checks that warehouse stock of every ingredient covers the requested number of portions.
     */
    public boolean checkIngredientsAvailability(float portions) {
        if (ingredientList == null || ingredientList.isEmpty()) {
            return false;
        }
        return ingredientList.stream()
                .allMatch(ingredient -> ingredient.getStockQuantity() >= ingredient.getMass() * portions);
    }

    @Override
    public BigDecimal getPrice() {
        return getSellingPrice();
    }
}
