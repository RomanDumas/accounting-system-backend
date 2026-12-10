package com.accountingsystem.pricetag.service;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.pricetag.IPriceTagService;
import com.accountingsystem.pricetag.ITagPrinterDriver;
import com.accountingsystem.pricetag.domain.PriceTag;
import com.accountingsystem.pricetag.domain.TagSize;
import com.accountingsystem.pricetag.repository.PriceTagRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * PriceTagSubsystem service matching UML PriceTagManager class.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class PriceTagManager implements IPriceTagService {

    private final PriceTagCreator priceTagCreator;
    private final ITagPrinterDriver tagPrinter;
    private final IProductCatalog productCatalog;
    private final PriceTagRepository priceTagRepository;

    @Override
    public List<Product> getOvernightPriceChanges() {
        LocalDateTime overnightStart = LocalDate.now().minusDays(1).atTime(20, 0);
        return productCatalog.findUpdatedSince(overnightStart).stream()
                .filter(Sellable.class::isInstance)
                .toList();
    }

    @Override
    public List<PriceTag> generateTagsByProductType(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return List.of();
        }
        List<PriceTag> tags = priceTagCreator.createPriceTagList(products);
        List<PriceTag> saved = priceTagRepository.saveAll(tags);
        tagPrinter.printPriceTag(products);
        return saved;
    }

    @Override
    public PrintJob printMorningReprintTags() {
        List<Product> changed = getOvernightPriceChanges();
        if (changed.isEmpty()) {
            throw new IllegalStateException("Немає товарів зі зміненою вночі ціною для ранкового друку");
        }
        List<PriceTag> tags = priceTagCreator.createPriceTagList(changed);
        tags.forEach(tag -> tag.setMorningReprint(true));
        List<PriceTag> saved = priceTagRepository.saveAll(tags);
        List<String> files = printSplitByTagSize(saved, "morning_reprint");
        log.info("Printed {} morning reprint tags -> {}", saved.size(), files);
        return new PrintJob(saved, files.get(0), files);
    }

    @Override
    public PrintJob printTobaccoTags() {
        List<Product> tobaccoProducts = productCatalog.findByCategory(ProductCategory.TABACCO);
        if (tobaccoProducts.isEmpty()) {
            throw new IllegalStateException("У каталозі немає тютюнових виробів (TABACCO)");
        }
        List<PriceTag> tags = priceTagCreator.createPriceTagList(tobaccoProducts);
        List<PriceTag> saved = priceTagRepository.saveAll(tags);
        String fileName = tagPrinter.printPriceTags(saved, "tobacco_small");
        return new PrintJob(saved, fileName, List.of(fileName));
    }

    @Override
    public PrintJob printTagsForProducts(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            throw new IllegalArgumentException("Оберіть хоча б один товар для друку цінника");
        }
        List<Product> products = productIds.stream()
                .map(id -> productCatalog.findById(id)
                        .orElseThrow(() -> new NoSuchElementException("Товар #" + id + " не знайдено")))
                .filter(Sellable.class::isInstance)
                .toList();
        if (products.isEmpty()) {
            throw new IllegalArgumentException("Жодна з вибраних позицій не є товаром для продажу");
        }
        List<PriceTag> tags = priceTagCreator.createPriceTagList(products);
        List<PriceTag> saved = priceTagRepository.saveAll(tags);
        List<String> files = printSplitByTagSize(saved, "custom");
        return new PrintJob(saved, files.get(0), files);
    }

    private List<String> printSplitByTagSize(List<PriceTag> saved, String jobPrefix) {
        List<PriceTag> standardTags = saved.stream()
                .filter(t -> t.getTagSize() != TagSize.SMALL_TOBACCO)
                .toList();
        List<PriceTag> tobaccoTags = saved.stream()
                .filter(t -> t.getTagSize() == TagSize.SMALL_TOBACCO)
                .toList();

        List<String> files = new ArrayList<>();
        if (!standardTags.isEmpty()) {
            files.add(tagPrinter.printPriceTags(standardTags, jobPrefix + "_standard"));
        }
        if (!tobaccoTags.isEmpty()) {
            files.add(tagPrinter.printPriceTags(tobaccoTags, jobPrefix + "_tobacco_small"));
        }
        return files;
    }

    @Override
    public List<PriceTag> findPrintHistory() {
        return priceTagRepository.findAllByOrderByCreatingDateDescIdDesc();
    }
}
