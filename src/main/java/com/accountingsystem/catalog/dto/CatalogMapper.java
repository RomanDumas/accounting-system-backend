package com.accountingsystem.catalog.dto;

import com.accountingsystem.catalog.domain.*;
import com.accountingsystem.catalog.dto.CatalogDtos.ProductDto;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

/**
 * Unproxies Hibernate product entities and maps them to {@link ProductDto}.
 */
@Component
public class CatalogMapper {

    public ProductDto toProductDto(Product raw) {
        Product p = (Product) Hibernate.unproxy(raw);
        Float mass = p instanceof LooseProduct lp ? lp.getMass() : null;
        Integer ingMass = p instanceof Ingredient ing ? ing.getMass() : null;
        String excise = p instanceof AlcoProduct ap ? ap.getExcise() : null;
        Float exciseDuty = p instanceof TobaccoProduct tp ? tp.getExciseDuty() : null;
        Boolean ingAvail = p instanceof FoodServiceProduct fsp ? fsp.checkIngredientsAvailability() : null;
        List<String> ingNames = p instanceof FoodServiceProduct fsp
                ? fsp.getIngredientList().stream().map(Ingredient::getName).toList()
                : List.of();
        List<BigDecimal> excisePrices = p instanceof TobaccoProduct tp
                ? tp.getAvailableExcisePrices()
                : List.of();
        String menuGroup = p instanceof FoodServiceProduct fsp ? fsp.getMenuGroup() : null;
        String itemVariant = p instanceof FoodServiceProduct fsp ? fsp.getItemVariant() : null;
        String portionSize = p instanceof FoodServiceProduct fsp ? fsp.getPortionSize() : null;
        String modifierLabel = p instanceof FoodServiceProduct fsp ? fsp.getModifierLabel() : null;
        UnitOfMeasure uom = p.getUnitOfMeasure() != null ? p.getUnitOfMeasure() : UnitOfMeasure.PCS;
        return new ProductDto(
                p.getId(),
                p.getBarcode(),
                p.getName(),
                p.getCategory(),
                uom,
                p.getClass().getSimpleName(),
                p instanceof Sellable,
                p instanceof AgeRestricted,
                p.getPurchasePrice(),
                p.getSellingPrice(),
                p.getPriceLastUpdated(),
                p.getStockQuantity(),
                mass,
                ingMass,
                excise,
                exciseDuty,
                ingAvail,
                ingNames,
                excisePrices,
                menuGroup,
                itemVariant,
                portionSize,
                modifierLabel
        );
    }
}
