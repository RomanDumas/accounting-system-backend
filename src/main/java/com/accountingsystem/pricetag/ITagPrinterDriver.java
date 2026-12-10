package com.accountingsystem.pricetag;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.pricetag.domain.PriceTag;

import java.util.List;

/**
 * Provided interface of TagPrintingDriver (Component Diagram).
 */
public interface ITagPrinterDriver {
    void printPriceTag(List<Product> productList);

    /**
     * Renders already created price tags and returns the name of the generated print file.
     */
    String printPriceTags(List<PriceTag> tags, String jobName);
}
