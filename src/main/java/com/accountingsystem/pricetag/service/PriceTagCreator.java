package com.accountingsystem.pricetag.service;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.TobaccoProduct;
import com.accountingsystem.pricetag.domain.PriceTag;
import com.accountingsystem.pricetag.domain.TagSize;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Domain creator mapping catalog products to printable PriceTag instances.
 */
@Component
public class PriceTagCreator {

    public List<PriceTag> createPriceTagList(List<Product> productList) {
        return productList.stream()
                .map(this::productToPriceTag)
                .toList();
    }

    public PriceTag productToPriceTag(Product product) {
        PriceTag tag = new PriceTag();
        tag.setName(product.getName());
        tag.setBarcode(product.getBarcode());
        tag.setCreatingDate(LocalDate.now());
        tag.setPrice(product.getSellingPrice());
        tag.setTagSize(resolveTagSize(product));
        tag.setMorningReprint(isRecentlyUpdatedOvernight(product.getPriceLastUpdated()));
        return tag;
    }

    private TagSize resolveTagSize(Product product) {
        if (product instanceof TobaccoProduct || product.getCategory() == ProductCategory.TABACCO) {
            return TagSize.SMALL_TOBACCO;
        }
        return TagSize.STANDARD;
    }

    private boolean isRecentlyUpdatedOvernight(LocalDateTime priceLastUpdated) {
        if (priceLastUpdated == null) {
            return false;
        }
        LocalDateTime overnightStart = LocalDate.now().minusDays(1).atTime(20, 0);
        return !priceLastUpdated.isBefore(overnightStart);
    }
}
