package com.accountingsystem.catalog;

import java.math.BigDecimal;

/**
 * Contract for products that can be sold at a cash register.
 */
public interface Sellable {
    Long getId();

    String getBarcode();

    String getName();

    ProductCategory getCategory();

    BigDecimal getPrice();
}
