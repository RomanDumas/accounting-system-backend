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
 * Age-restricted alcoholic product carrying an excise stamp identifier.
 */
@Entity
@Table(name = "alco_products")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class AlcoProduct extends Product implements Sellable, AgeRestricted {

    @Column(name = "excise", nullable = false)
    private String excise;

    @Override
    public BigDecimal getPrice() {
        return getSellingPrice();
    }
}
