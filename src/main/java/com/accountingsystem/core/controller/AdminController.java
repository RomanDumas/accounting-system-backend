package com.accountingsystem.core.controller;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.dto.CatalogDtos.ProductDto;
import com.accountingsystem.catalog.dto.CatalogMapper;
import com.accountingsystem.core.dto.AdminDtos.CashOperationDto;
import com.accountingsystem.core.dto.AdminDtos.EncashmentRequest;
import com.accountingsystem.core.service.AccountingSystem;
import com.accountingsystem.core.service.DateRange;
import com.accountingsystem.core.service.SalesAnalytics;
import com.accountingsystem.integration.hardware.ReceiptPrinter;
import com.accountingsystem.integration.network.CentralNetworkServer;
import com.accountingsystem.pos.IPOSOperations;
import com.accountingsystem.pos.domain.CashOperation;
import com.accountingsystem.pos.dto.PosMapper;
import com.accountingsystem.users.dto.UserDtos.EmployeeDto;
import com.accountingsystem.users.dto.UserMapper;
import com.accountingsystem.users.repository.EmployeeRepository;
import com.accountingsystem.users.service.CurrentEmployeeProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequiredArgsConstructor
public class AdminController {

    private final AccountingSystem accountingSystem;
    private final IPOSOperations posOperations;
    private final CentralNetworkServer centralNetworkServer;
    private final IProductCatalog productCatalog;
    private final ReceiptPrinter receiptPrinter;
    private final CurrentEmployeeProvider employeeProvider;
    private final EmployeeRepository employeeRepository;
    private final UserMapper userMapper;
    private final CatalogMapper catalogMapper;
    private final PosMapper posMapper;

    @GetMapping("/api/admin/employees")
    @PreAuthorize("hasRole('ADMIN')")
    public List<EmployeeDto> listEmployees() {
        return employeeRepository.findAll().stream().map(userMapper::toEmployeeDto).toList();
    }

    @GetMapping("/api/admin/analytics")
    @PreAuthorize("hasRole('ADMIN')")
    public SalesAnalytics analytics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime start,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime end,
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) ProductCategory category,
            @RequestParam(required = false) String search) {
        return accountingSystem.viewAnalytics(new DateRange(start, end), employeeId, category, search);
    }

    @PostMapping({"/api/admin/encashment", "/api/pos/encashment"})
    @PreAuthorize("hasRole('ADMIN')")
    public CashOperationDto performEncashment(@RequestBody(required = false) EncashmentRequest body) {
        CashOperation op = posOperations.performEncashment(
                body != null ? body.denominations() : List.of(),
                body != null ? body.manualAmount() : null,
                body != null ? body.comment() : null,
                employeeProvider.getCurrentEmployee()
        );
        return posMapper.toCashOperationDto(op, posOperations.getCashierRegister().getCurrentCashBalance());
    }

    @GetMapping("/api/admin/encashments")
    @PreAuthorize("hasRole('ADMIN')")
    public List<CashOperationDto> listEncashments() {
        BigDecimal balance = posOperations.getCashierRegister().getCurrentCashBalance();
        return posOperations.findEncashments().stream()
                .map(op -> posMapper.toCashOperationDto(op, balance))
                .toList();
    }

    @PostMapping("/api/central-server/sync-prices")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProductDto> syncPrices(@RequestBody Map<String, BigDecimal> priceUpdates) {
        centralNetworkServer.pushPriceUpdates(priceUpdates);
        return productCatalog.findAllProducts().stream().map(catalogMapper::toProductDto).toList();
    }

    @PostMapping("/api/central-server/simulate-overnight")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProductDto> simulateOvernightSync() {
        Map<String, BigDecimal> updates = centralNetworkServer.buildSampleOvernightUpdates(
                productCatalog.findAllProducts());
        centralNetworkServer.pushPriceUpdates(updates);
        return productCatalog.findAllProducts().stream().map(catalogMapper::toProductDto).toList();
    }

    @GetMapping("/api/prints")
    public List<String> listGeneratedPrints() {
        return receiptPrinter.listGeneratedFiles();
    }

    @GetMapping("/api/prints/{fileName}")
    public ResponseEntity<Resource> downloadPrint(@PathVariable String fileName) {
        Path file = receiptPrinter.resolveFile(fileName);
        if (!Files.exists(file) || !Files.isRegularFile(file)) {
            throw new NoSuchElementException("PDF-файл '" + fileName + "' не знайдено");
        }
        Resource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + file.getFileName() + "\"")
                .body(resource);
    }
}
