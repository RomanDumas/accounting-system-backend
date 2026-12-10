package com.accountingsystem.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Weight-based retail product sold by mass.
 */
@Entity
@Table(name = "loose_products")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
public class LooseProduct extends Product implements Sellable {

    @Column(name = "mass", nullable = false)
    private float mass;

    public LooseProduct() {
        setUnitOfMeasure(UnitOfMeasure.KG);
    }

    @Override
    public BigDecimal getPrice() {
        return getSellingPrice();
    }
}
