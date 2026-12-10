package com.accountingsystem.pricetag.controller;

import com.accountingsystem.catalog.dto.CatalogDtos.ProductDto;
import com.accountingsystem.catalog.dto.CatalogMapper;
import com.accountingsystem.pricetag.IPriceTagService;
import com.accountingsystem.pricetag.dto.PriceTagDtos;
import com.accountingsystem.pricetag.dto.PriceTagDtos.PriceTagDto;
import com.accountingsystem.pricetag.dto.PriceTagDtos.PriceTagPrintResponseDto;
import com.accountingsystem.pricetag.dto.PriceTagDtos.PrintCustomTagsRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/pricetags")
@RequiredArgsConstructor
public class PriceTagController {

    private final IPriceTagService priceTagService;
    private final CatalogMapper catalogMapper;

    @GetMapping("/overnight")
    public List<ProductDto> overnightPriceChanges() {
        return priceTagService.getOvernightPriceChanges().stream().map(catalogMapper::toProductDto).toList();
    }

    @GetMapping("/history")
    public List<PriceTagDto> printHistory() {
        return priceTagService.findPrintHistory().stream().map(PriceTagDtos::toPriceTagDto).toList();
    }

    @PostMapping("/print/morning")
    public PriceTagPrintResponseDto printMorningReprint() {
        IPriceTagService.PrintJob job = priceTagService.printMorningReprintTags();
        return new PriceTagPrintResponseDto(
                job.tags().stream().map(PriceTagDtos::toPriceTagDto).toList(),
                job.fileName(),
                job.fileNames()
        );
    }

    @PostMapping("/print/tobacco")
    public PriceTagPrintResponseDto printTobaccoTags() {
        IPriceTagService.PrintJob job = priceTagService.printTobaccoTags();
        return new PriceTagPrintResponseDto(
                job.tags().stream().map(PriceTagDtos::toPriceTagDto).toList(),
                job.fileName(),
                job.fileNames()
        );
    }

    @PostMapping("/print/custom")
    public PriceTagPrintResponseDto printCustomTags(@Valid @RequestBody PrintCustomTagsRequest request) {
        IPriceTagService.PrintJob job = priceTagService.printTagsForProducts(request.productIds());
        return new PriceTagPrintResponseDto(
                job.tags().stream().map(PriceTagDtos::toPriceTagDto).toList(),
                job.fileName(),
                job.fileNames()
        );
    }
}
