package com.accountingsystem.pricetag;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.pricetag.domain.PriceTag;

import java.util.List;

/**
 * Provided interface of PriceTagSubsystem (Component Diagram).
 */
public interface IPriceTagService {
    List<Product> getOvernightPriceChanges();

    List<PriceTag> generateTagsByProductType(List<Product> products);

    PrintJob printMorningReprintTags();

    PrintJob printTobaccoTags();

    PrintJob printTagsForProducts(List<Long> productIds);

    List<PriceTag> findPrintHistory();

    /**
     * Result of a price tag print job: created tags and the generated PDF file name(s).
     */
    record PrintJob(List<PriceTag> tags, String fileName, List<String> fileNames) {
        public PrintJob(List<PriceTag> tags, String fileName) {
            this(tags, fileName, fileName != null ? List.of(fileName) : List.of());
        }
    }
}
