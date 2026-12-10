package com.accountingsystem.warehouse.controller;

import com.accountingsystem.core.service.AccountingSystem;
import com.accountingsystem.users.service.CurrentEmployeeProvider;
import com.accountingsystem.warehouse.IWarehouseService;
import com.accountingsystem.warehouse.domain.InventoryAct;
import com.accountingsystem.warehouse.domain.StockTransfer;
import com.accountingsystem.warehouse.domain.Store;
import com.accountingsystem.warehouse.domain.SupplyOrder;
import com.accountingsystem.warehouse.dto.WarehouseDtos.*;
import com.accountingsystem.warehouse.dto.WarehouseMapper;
import com.accountingsystem.warehouse.service.WarehouseDocumentPdfExporter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST endpoints for WarehouseModule: InventoryAct, WriteOffDocument, SupplyOrder, StockTransfer, and OpenPDF forms.
 */
@RestController
@RequestMapping("/api/warehouse")
@RequiredArgsConstructor
public class WarehouseController {

    private final IWarehouseService warehouseService;
    private final AccountingSystem orchestrator;
    private final CurrentEmployeeProvider employeeProvider;
    private final WarehouseDocumentPdfExporter pdfExporter;
    private final WarehouseMapper dtoMapper;

    @GetMapping("/inventory")
    public List<InventoryActDto> allInventoryActs() {
        return warehouseService.findAllInventoryActs().stream().map(dtoMapper::toInventoryActDto).toList();
    }

    @PostMapping("/inventory")
    @PreAuthorize("hasRole('ADMIN')")
    public InventoryActDto startInventory(@Valid @RequestBody InitiateInventoryRequest body) {
        InventoryAct created = warehouseService.initiateInventoryAct(
                body.category(), employeeProvider.getCurrentEmployee());
        return dtoMapper.toInventoryActDto(created);
    }

    @PutMapping("/inventory/{actId}/counts")
    public InventoryActDto submitCounts(@PathVariable Long actId, @RequestBody Map<Long, Float> actualQuantities) {
        return dtoMapper.toInventoryActDto(warehouseService.submitInventoryCounts(actId, actualQuantities));
    }

    @PostMapping("/inventory/{actId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public InventoryActDto rejectInventory(@PathVariable Long actId) {
        return dtoMapper.toInventoryActDto(
                warehouseService.rejectInventoryAct(actId, employeeProvider.getCurrentEmployee()));
    }

    @PostMapping("/inventory/{actId}/confirm")
    @PreAuthorize("hasRole('ADMIN')")
    public InventoryActDto confirmInventory(@PathVariable Long actId) {
        InventoryAct act = warehouseService.findInventoryAct(actId);
        return dtoMapper.toInventoryActDto(
                orchestrator.confirmInventory(act, employeeProvider.getCurrentEmployee()));
    }

    @GetMapping("/inventory/{id}/pdf")
    public ResponseEntity<byte[]> exportInventoryPdf(@PathVariable Long id) {
        InventoryAct act = warehouseService.findInventoryAct(id);
        byte[] pdf = pdfExporter.exportInventoryActPdf(act, resolveStoreLabel(warehouseService.getStoreId()));
        return pdfResponse(pdf, "inventory_act_" + id + ".pdf");
    }

    @GetMapping("/write-offs")
    public List<WriteOffDto> allWriteOffs() {
        return warehouseService.findAllWriteOffs().stream().map(dtoMapper::toWriteOffDto).toList();
    }

    @PostMapping("/write-offs")
    public WriteOffDto createWriteOff(@Valid @RequestBody CreateWriteOffRequest body) {
        return dtoMapper.toWriteOffDto(warehouseService.createAndApproveWriteOff(
                body.reason(), body.items(), employeeProvider.getCurrentEmployee()));
    }

    @GetMapping("/suppliers")
    public List<SupplierDto> allSuppliers() {
        return warehouseService.findAllSuppliers().stream().map(dtoMapper::toSupplierDto).toList();
    }

    @GetMapping("/supply-orders")
    public List<SupplyOrderDto> allSupplyOrders() {
        return warehouseService.findAllSupplyOrders().stream().map(dtoMapper::toSupplyOrderDto).toList();
    }

    @PostMapping("/supply-orders")
    @PreAuthorize("hasRole('ADMIN')")
    public SupplyOrderDto createSupplyOrder(@Valid @RequestBody CreateSupplyOrderRequest body) {
        return dtoMapper.toSupplyOrderDto(warehouseService.createSupplyOrder(
                body.supplierId(), body.expectedDeliveryDate(), body.items(), employeeProvider.getCurrentEmployee()));
    }

    @PostMapping("/supply-orders/{orderId}/receive")
    @PreAuthorize("hasRole('ADMIN')")
    public SupplyOrderDto receiveSupply(@PathVariable Long orderId) {
        return dtoMapper.toSupplyOrderDto(warehouseService.receiveSupply(orderId));
    }

    @GetMapping({"/supplies/{id}/pdf", "/supply-orders/{id}/pdf"})
    public ResponseEntity<byte[]> exportSupplyPdf(@PathVariable Long id) {
        SupplyOrder order = warehouseService.findSupplyOrder(id);
        byte[] pdf = pdfExporter.exportSupplyOrderPdf(order, resolveStoreLabel(warehouseService.getStoreId()));
        return pdfResponse(pdf, "supply_order_" + id + ".pdf");
    }

    @GetMapping("/transfers")
    public List<StockTransferDto> allTransfers() {
        return warehouseService.findAllStockTransfers().stream().map(dtoMapper::toStockTransferDto).toList();
    }

    @PostMapping("/transfers")
    @PreAuthorize("hasRole('ADMIN')")
    public StockTransferDto createTransfer(@Valid @RequestBody CreateTransferRequest body) {
        return dtoMapper.toStockTransferDto(warehouseService.createStockTransfer(
                body.sourceStoreId(), body.targetStoreId(), body.sentItems(), employeeProvider.getCurrentEmployee()));
    }

    @PostMapping("/transfers/{transferId}/receive")
    @PreAuthorize("hasRole('ADMIN')")
    public StockTransferDto receiveTransfer(@PathVariable Long transferId,
                                            @RequestBody(required = false) Map<Long, Float> receivedItems) {
        return dtoMapper.toStockTransferDto(orchestrator.approveStockTransfer(
                transferId, employeeProvider.getCurrentEmployee(), receivedItems == null ? Map.of() : receivedItems));
    }

    @PostMapping("/transfers/{transferId}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    public StockTransferDto resolveDiscrepancy(@PathVariable Long transferId,
                                               @Valid @RequestBody ResolveTransferRequest body) {
        return dtoMapper.toStockTransferDto(orchestrator.resolveDiscrepancy(
                transferId, employeeProvider.getCurrentEmployee(), body.resolution()));
    }

    @GetMapping("/transfers/{id}/pdf")
    public ResponseEntity<byte[]> exportTransferPdf(@PathVariable Long id) {
        StockTransfer transfer = warehouseService.findStockTransfer(id);
        byte[] pdf = pdfExporter.exportStockTransferPdf(
                transfer,
                resolveStoreLabel(transfer.getSourceStoreId()),
                resolveStoreLabel(transfer.getTargetStoreId())
        );
        return pdfResponse(pdf, "stock_transfer_" + id + ".pdf");
    }

    private String resolveStoreLabel(int storeId) {
        return warehouseService.findStoreById(storeId)
                .map(Store::getName)
                .orElse("Магазин #" + storeId);
    }

    private static ResponseEntity<byte[]> pdfResponse(byte[] pdf, String fileName) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileName + "\"")
                .body(pdf);
    }
}
