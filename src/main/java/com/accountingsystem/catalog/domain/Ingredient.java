package com.accountingsystem.catalog.domain;

import com.accountingsystem.warehouse.domain.Warehouse;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Warehouse ingredient used for FoodServiceProduct preparation.
 * Intentionally does NOT implement Sellable and cannot be sold standalone.
 */
@Entity
@Table(name = "ingredients")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
public class Ingredient extends Product {

    @Column(name = "mass", nullable = false)
    private int mass;

    public Ingredient() {
        setUnitOfMeasure(UnitOfMeasure.G);
    }
}
