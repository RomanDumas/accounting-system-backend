package com.accountingsystem.api;

import com.accountingsystem.api.dto.ApiDtos.CashOperationDto;
import com.accountingsystem.api.dto.ApiDtos.EmployeeDto;
import com.accountingsystem.api.dto.ApiDtos.EncashmentRequest;
import com.accountingsystem.api.dto.ApiDtos.ProductDto;
import com.accountingsystem.api.dto.DtoMapper;
import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.ProductCategory;
import com.accountingsystem.core.AccountingSystem;
import com.accountingsystem.core.DateRange;
import com.accountingsystem.core.SalesAnalytics;
import com.accountingsystem.integration.CentralNetworkServer;
import com.accountingsystem.integration.ReceiptPrinter;
import com.accountingsystem.pos.CashOperation;
import com.accountingsystem.pos.IPOSOperations;
import com.accountingsystem.users.CurrentEmployeeProvider;
import com.accountingsystem.users.EmployeeRepository;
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
    private final DtoMapper mapper;

    @GetMapping("/api/admin/employees")
    @PreAuthorize("hasRole('ADMIN')")
    public List<EmployeeDto> listEmployees() {
        return employeeRepository.findAll().stream().map(mapper::toEmployeeDto).toList();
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
        return mapper.toCashOperationDto(op, posOperations.getCashierRegister().getCurrentCashBalance());
    }

    @GetMapping("/api/admin/encashments")
    @PreAuthorize("hasRole('ADMIN')")
    public List<CashOperationDto> listEncashments() {
        BigDecimal balance = posOperations.getCashierRegister().getCurrentCashBalance();
        return posOperations.findEncashments().stream()
                .map(op -> mapper.toCashOperationDto(op, balance))
                .toList();
    }

    @PostMapping("/api/central-server/sync-prices")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProductDto> syncPrices(@RequestBody Map<String, BigDecimal> priceUpdates) {
        centralNetworkServer.pushPriceUpdates(priceUpdates);
        return productCatalog.findAllProducts().stream().map(mapper::toProductDto).toList();
    }

    @PostMapping("/api/central-server/simulate-overnight")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProductDto> simulateOvernightSync() {
        Map<String, BigDecimal> updates = centralNetworkServer.buildSampleOvernightUpdates(
                productCatalog.findAllProducts());
        centralNetworkServer.pushPriceUpdates(updates);
        return productCatalog.findAllProducts().stream().map(mapper::toProductDto).toList();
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
