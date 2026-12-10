package com.accountingsystem.catalog.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.List;

/**
 * Age-restricted tobacco product with excise duty rate and pack MRC excise prices.
 */
@Entity
@Table(name = "tobacco_products")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class TobaccoProduct extends Product implements Sellable, AgeRestricted {

    @Column(name = "excise_duty", nullable = false)
    private float exciseDuty;

    @Column(name = "mrc_prices", length = 255)
    private String mrcPrices;

    public List<BigDecimal> getAvailableExcisePrices() {
        if (mrcPrices == null || mrcPrices.isBlank()) {
            BigDecimal base = getSellingPrice() != null ? getSellingPrice().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            return List.of(base);
        }
        return Arrays.stream(mrcPrices.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> new BigDecimal(s).setScale(2, RoundingMode.HALF_UP))
                .toList();
    }

    public void setAvailableExcisePrices(List<BigDecimal> prices) {
        if (prices == null || prices.isEmpty()) {
            this.mrcPrices = null;
            return;
        }
        this.mrcPrices = prices.stream()
                .map(p -> p.setScale(2, RoundingMode.HALF_UP).toPlainString())
                .reduce((a, b) -> a + "," + b)
                .orElse(null);
    }

    @Override
    public BigDecimal getPrice() {
        return getSellingPrice();
    }
}
