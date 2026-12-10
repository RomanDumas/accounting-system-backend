package com.accountingsystem.catalog.dto;

import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.UnitOfMeasure;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * REST DTO records for ProductCatalogModule.
 */
public final class CatalogDtos {

    private CatalogDtos() {
    }

    public record ProductDto(
            Long id,
            String barcode,
            String name,
            ProductCategory category,
            UnitOfMeasure unitOfMeasure,
            String productType,
            boolean sellable,
            boolean ageRestricted,
            BigDecimal purchasePrice,
            BigDecimal sellingPrice,
            LocalDateTime priceLastUpdated,
            float stockQuantity,
            Float mass,
            Integer ingredientMass,
            String excise,
            Float exciseDuty,
            Boolean ingredientsAvailable,
            List<String> ingredientNames,
            List<BigDecimal> availableExcisePrices,
            String menuGroup,
            String itemVariant,
            String portionSize,
            String modifierLabel
    ) {
    }
}
