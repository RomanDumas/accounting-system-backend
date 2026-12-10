package com.accountingsystem.warehouse;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.Sellable;

import java.util.List;

/**
 * Provided interface of WarehouseModule for POS deduction and ingredient validation.
 */
public interface IInventoryDeduction {
    boolean checkIngredientsAvailability(Product product);

    /**
     * Checks availability for the given number of portions/units (already scanned + new one).
     */
    boolean checkIngredientsAvailability(Product product, float quantity);

    void deductSoldItems(List<Sellable> productList);

    void deductSoldItem(Sellable product, float quantity);

    void restoreSoldItem(Sellable product, float quantity);
}
