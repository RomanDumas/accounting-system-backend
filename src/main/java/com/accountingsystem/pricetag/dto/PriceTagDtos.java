package com.accountingsystem.pricetag.dto;

import com.accountingsystem.pricetag.domain.PriceTag;
import com.accountingsystem.pricetag.domain.TagSize;
import jakarta.validation.constraints.NotEmpty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * REST DTO records for PriceTagSubsystem.
 */
public final class PriceTagDtos {

    private PriceTagDtos() {
    }

    public record PriceTagDto(
            Long id,
            String name,
            String barcode,
            LocalDate creatingDate,
            BigDecimal price,
            TagSize tagSize,
            boolean morningReprint
    ) {
    }

    public record PriceTagPrintResponseDto(List<PriceTagDto> tags, String fileName, List<String> fileNames) {
    }

    public record PrintCustomTagsRequest(@NotEmpty List<Long> productIds) {
    }

    public static PriceTagDto toPriceTagDto(PriceTag tag) {
        return new PriceTagDto(
                tag.getId(),
                tag.getName(),
                tag.getBarcode(),
                tag.getCreatingDate(),
                tag.getPrice(),
                tag.getTagSize(),
                tag.isMorningReprint()
        );
    }
}
