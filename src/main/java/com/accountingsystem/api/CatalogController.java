package com.accountingsystem.api;

import com.accountingsystem.api.dto.ApiDtos.ProductDto;
import com.accountingsystem.api.dto.DtoMapper;
import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.Ingredient;
import com.accountingsystem.catalog.ProductCategory;
import com.accountingsystem.catalog.Sellable;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final IProductCatalog productCatalog;
    private final DtoMapper mapper;

    @GetMapping("/products")
    public List<ProductDto> listProducts(@RequestParam(required = false) ProductCategory category,
                                         @RequestParam(defaultValue = "false") boolean sellableOnly) {
        var source = category != null
                ? productCatalog.findByCategory(category)
                : productCatalog.findAllProducts();
        return source.stream()
                .map(mapper::toProductDto)
                .filter(dto -> !sellableOnly || dto.sellable())
                .toList();
    }

    @GetMapping("/products/barcode/{barcode}")
    public ProductDto getByBarcode(@PathVariable String barcode) {
        return productCatalog.findByBarcode(barcode)
                .map(mapper::toProductDto)
                .orElseThrow(() -> new NoSuchElementException("Товар зі штрихкодом " + barcode + " не знайдено"));
    }

    @GetMapping("/ingredients")
    public List<ProductDto> listIngredients() {
        return productCatalog.findAllProducts().stream()
                .map(mapper::toProductDto)
                .filter(dto -> !dto.sellable())
                .toList();
    }
}
