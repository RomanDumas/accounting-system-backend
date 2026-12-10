package com.accountingsystem.catalog.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Standard unit-priced retail product.
 */
@Entity
@Table(name = "regular_products")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class RegularProduct extends Product implements Sellable {

    @Override
    public BigDecimal getPrice() {
        return getSellingPrice();
    }
}
