package com.accountingsystem.api;

import com.accountingsystem.api.dto.ApiDtos.PriceTagDto;
import com.accountingsystem.api.dto.ApiDtos.PriceTagPrintResponseDto;
import com.accountingsystem.api.dto.ApiDtos.PrintCustomTagsRequest;
import com.accountingsystem.api.dto.ApiDtos.ProductDto;
import com.accountingsystem.api.dto.DtoMapper;
import com.accountingsystem.pricetag.IPriceTagService;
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
    private final DtoMapper mapper;

    @GetMapping("/overnight")
    public List<ProductDto> overnightPriceChanges() {
        return priceTagService.getOvernightPriceChanges().stream().map(mapper::toProductDto).toList();
    }

    @GetMapping("/history")
    public List<PriceTagDto> printHistory() {
        return priceTagService.findPrintHistory().stream().map(mapper::toPriceTagDto).toList();
    }

    @PostMapping("/print/morning")
    public PriceTagPrintResponseDto printMorningReprint() {
        IPriceTagService.PrintJob job = priceTagService.printMorningReprintTags();
        return new PriceTagPrintResponseDto(
                job.tags().stream().map(mapper::toPriceTagDto).toList(),
                job.fileName(),
                job.fileNames()
        );
    }

    @PostMapping("/print/tobacco")
    public PriceTagPrintResponseDto printTobaccoTags() {
        IPriceTagService.PrintJob job = priceTagService.printTobaccoTags();
        return new PriceTagPrintResponseDto(
                job.tags().stream().map(mapper::toPriceTagDto).toList(),
                job.fileName(),
                job.fileNames()
        );
    }

    @PostMapping("/print/custom")
    public PriceTagPrintResponseDto printCustomTags(@Valid @RequestBody PrintCustomTagsRequest request) {
        IPriceTagService.PrintJob job = priceTagService.printTagsForProducts(request.productIds());
        return new PriceTagPrintResponseDto(
                job.tags().stream().map(mapper::toPriceTagDto).toList(),
                job.fileName(),
                job.fileNames()
        );
    }
}
