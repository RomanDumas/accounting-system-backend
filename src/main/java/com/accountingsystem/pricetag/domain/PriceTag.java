package com.accountingsystem.pricetag.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Printable shelf price tag entity matching UML PriceTag class.
 */
@Entity
@Table(name = "price_tags")
@Getter
@Setter
@NoArgsConstructor
public class PriceTag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "barcode", nullable = false)
    private String barcode;

    @Column(name = "creating_date", nullable = false)
    private LocalDate creatingDate;

    @Column(name = "price", nullable = false, precision = 19, scale = 2)
    private BigDecimal price;

    @Enumerated(EnumType.STRING)
    @Column(name = "tag_size", nullable = false, length = 50)
    private TagSize tagSize;

    @Column(name = "is_morning_reprint", nullable = false)
    private boolean isMorningReprint;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PriceTag priceTag)) return false;
        return id != null && Objects.equals(id, priceTag.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
