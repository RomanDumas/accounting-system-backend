package com.accountingsystem.pos.controller;

import com.accountingsystem.core.dto.AdminDtos.CashOperationDto;
import com.accountingsystem.core.dto.AdminDtos.EditShiftTimeRequest;
import com.accountingsystem.core.dto.AdminDtos.OverrideReceiptStatusRequest;
import com.accountingsystem.core.dto.AdminDtos.ToggleRequest;
import com.accountingsystem.core.service.AccountingSystem;
import com.accountingsystem.integration.fiscal.IFiscalGateway;
import com.accountingsystem.integration.hardware.BankPOSTerminal;
import com.accountingsystem.pos.IPOSOperations;
import com.accountingsystem.pos.IShiftAutoClose;
import com.accountingsystem.pos.domain.CashDenomination;
import com.accountingsystem.pos.domain.CashOperation;
import com.accountingsystem.pos.domain.Receipt;
import com.accountingsystem.pos.domain.RegisterMode;
import com.accountingsystem.pos.domain.Shift;
import com.accountingsystem.pos.domain.XReport;
import com.accountingsystem.pos.domain.ZReport;
import com.accountingsystem.pos.dto.PosDtos.*;
import com.accountingsystem.pos.dto.PosMapper;
import com.accountingsystem.users.service.CurrentEmployeeProvider;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for POSAndFiscalModule: terminal state machine, shifts, checkout, postponed receipts,
 * returns, service cash operations, PRRO, and X/Z reports with problematic-receipt pre-check.
 */
@RestController
@RequestMapping("/api/pos")
@RequiredArgsConstructor
public class PosController {

    private final IPOSOperations posOps;
    private final IShiftAutoClose shiftAutoClose;
    private final AccountingSystem orchestrator;
    private final IFiscalGateway fiscalGateway;
    private final BankPOSTerminal bankTerminal;
    private final CurrentEmployeeProvider employeeProvider;
    private final PosMapper dtoMapper;

    @GetMapping("/state")
    public PosStateDto currentState() {
        return snapshotState();
    }

    @PostMapping("/mode")
    public PosStateDto changeMode(@Valid @RequestBody SwitchModeRequest body) {
        if (body.mode() == RegisterMode.SELF_SERVICE_MODE) {
            posOps.returnToSelfServiceMode();
        } else {
            orchestrator.chooseCashRegister(body.mode());
        }
        return snapshotState();
    }

    @PostMapping("/shifts/open")
    public ShiftDto openShift() {
        Shift opened = orchestrator.openShift(employeeProvider.getCurrentEmployee());
        return dtoMapper.toShiftDto(opened);
    }

    @PostMapping("/shifts/{shiftId}/close")
    public ShiftDto closeShift(@PathVariable Long shiftId,
                               @RequestBody(required = false) CloseShiftRequest body) {
        List<CashDenomination> denoms = body != null && body.denominations() != null
                ? body.denominations() : List.of();
        return dtoMapper.toShiftDto(posOps.closeShift(shiftId, denoms));
    }

    @GetMapping("/shifts")
    public List<ShiftDto> listShifts() {
        return posOps.findAllShifts().stream().map(dtoMapper::toShiftDto).toList();
    }

    @PutMapping("/shifts/{shiftId}/time")
    @PreAuthorize("hasRole('ADMIN')")
    public ShiftDto updateShiftTime(@PathVariable Long shiftId, @Valid @RequestBody EditShiftTimeRequest body) {
        Shift probe = new Shift();
        probe.setId(shiftId);
        return dtoMapper.toShiftDto(orchestrator.editShiftTime(probe, body.startDateTime(), body.endDateTime()));
    }

    @PostMapping("/shifts/auto-close")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ShiftDto> forceAutoCloseShifts() {
        shiftAutoClose.closeAllShifts(shiftAutoClose.findOpenShifts());
        return listShifts();
    }

    @PostMapping("/service/start")
    public PosStateDto startCustomerService(@RequestBody(required = false) ModeRequest body) {
        posOps.startCustomerService(body != null ? body.mode() : null);
        return snapshotState();
    }

    @PostMapping("/service/scan")
    public PosStateDto scanBarcode(@Valid @RequestBody ScanRequest body) {
        posOps.scanProduct(body.mode(), body.barcode(), body.exciseStamp(), body.selectedExcisePrice(), body.sauces());
        return snapshotState();
    }

    @PostMapping("/service/authorize")
    public PosStateDto authorizeBadge(@Valid @RequestBody AuthorizeRequest body) {
        posOps.authorizeEmployeeOnRegister(
                body.mode(), body.badgeBarcode(), body.approveAge(), body.enterCashierMode());
        return snapshotState();
    }

    @PostMapping("/service/exit-menu")
    public PosStateDto exitCashierMenu(@RequestBody(required = false) ModeRequest body) {
        posOps.exitServiceMenu(body != null ? body.mode() : null);
        return snapshotState();
    }

    @PostMapping("/service/storno")
    public PosStateDto removeReceiptItem(@Valid @RequestBody StornoRequest body) {
        posOps.stornoItem(body.mode(), body.productId());
        return snapshotState();
    }

    @PostMapping("/service/quantity")
    public PosStateDto updateReceiptItemQuantity(@Valid @RequestBody QuantityRequest body) {
        posOps.changeItemQuantity(body.mode(), body.productId(), body.quantity());
        return snapshotState();
    }

    @PostMapping("/service/loyalty")
    public PosStateDto applyLoyalty(@Valid @RequestBody LoyaltyRequest body) {
        posOps.applyLoyaltyCard(body.mode(), body.phoneOrBarcode());
        return snapshotState();
    }

    @PostMapping("/service/pay")
    public PaymentResponseDto payReceipt(@Valid @RequestBody PaymentRequest body) {
        Receipt completed = posOps.processPayment(body.mode(), body.paymentType(), body.amount());
        orchestrator.registerCompletedSale(completed);
        return new PaymentResponseDto(dtoMapper.toReceiptDto(completed), snapshotState(), posOps.getLastPrintedFile());
    }

    @PostMapping("/service/cancel")
    public PosStateDto cancelReceipt(@RequestBody(required = false) ModeRequest body) {
        posOps.cancelActiveReceipt(body != null ? body.mode() : null);
        return snapshotState();
    }

    // ---------- Postponed receipts ----------
    @PostMapping("/receipts/{id}/postpone")
    public ReceiptDto postponeReceipt(@PathVariable Long id) {
        return dtoMapper.toReceiptDto(posOps.postponeReceipt(id));
    }

    @GetMapping("/receipts/postponed")
    public List<ReceiptDto> listPostponedReceipts() {
        return posOps.findPostponedReceipts().stream().map(dtoMapper::toReceiptDto).toList();
    }

    @PostMapping("/receipts/{id}/resume")
    public ReceiptDto resumeReceipt(@PathVariable Long id, @RequestBody(required = false) ModeRequest body) {
        return dtoMapper.toReceiptDto(posOps.resumeReceipt(id, body != null ? body.mode() : null));
    }

    // ---------- Problematic receipts resolution before Z-Report ----------
    @PostMapping("/receipts/{id}/fiscalize")
    public ReceiptDto fiscalizeProblematicReceipt(@PathVariable Long id) {
        return dtoMapper.toReceiptDto(
                posOps.fiscalizeProblematicReceipt(id, employeeProvider.getCurrentEmployee()));
    }

    @PostMapping("/receipts/{id}/void")
    public ReceiptDto voidProblematicReceipt(@PathVariable Long id) {
        return dtoMapper.toReceiptDto(
                posOps.voidProblematicReceipt(id, employeeProvider.getCurrentEmployee()));
    }

    // ---------- Service cash operations & product returns ----------
    @PostMapping("/cash-in")
    public CashOperationDto cashIn(@Valid @RequestBody CashMovementRequest body) {
        CashOperation op = posOps.cashIn(body.amount(), body.comment(), employeeProvider.getCurrentEmployee());
        return dtoMapper.toCashOperationDto(op, posOps.getCashierRegister().getCurrentCashBalance());
    }

    @PostMapping("/cash-out")
    public CashOperationDto cashOut(@Valid @RequestBody CashMovementRequest body) {
        CashOperation op = posOps.cashOut(body.amount(), body.comment(), employeeProvider.getCurrentEmployee());
        return dtoMapper.toCashOperationDto(op, posOps.getCashierRegister().getCurrentCashBalance());
    }

    @GetMapping("/cash-operations")
    public List<CashOperationDto> listCashOperations() {
        BigDecimal balance = posOps.getCashierRegister().getCurrentCashBalance();
        return posOps.findAllCashOperations().stream()
                .map(op -> dtoMapper.toCashOperationDto(op, balance))
                .toList();
    }

    @PostMapping("/return")
    public ReceiptDto returnItems(@Valid @RequestBody ReturnRequest body) {
        Receipt returned = posOps.processReturn(
                body.receiptId(), body.items(), body.reason(), employeeProvider.getCurrentEmployee());
        return dtoMapper.toReceiptDto(returned);
    }

    @PostMapping("/cash/reconcile")
    public IPOSOperations.CashReconciliation reconcileCash(@RequestBody List<CashDenomination> denominations) {
        return orchestrator.reconcileCash(denominations);
    }

    @GetMapping("/receipts")
    public List<ReceiptDto> listReceipts() {
        return orchestrator.checkReceipts().stream().map(dtoMapper::toReceiptDto).toList();
    }

    @PutMapping("/receipts/{receiptId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ReceiptDto overrideReceiptStatus(@PathVariable Long receiptId,
                                            @Valid @RequestBody OverrideReceiptStatusRequest body) {
        Receipt probe = new Receipt();
        probe.setId(receiptId);
        Receipt updated = orchestrator.overrideReceiptStatus(
                probe, body.status(), employeeProvider.getCurrentEmployee());
        return dtoMapper.toReceiptDto(updated);
    }

    @GetMapping("/reports/z/check")
    public ZReportCheckDto checkBeforeZReport() {
        List<ReceiptDto> problematic = posOps.findProblematicReceipts().stream()
                .map(dtoMapper::toReceiptDto)
                .toList();
        return new ZReportCheckDto(problematic.isEmpty(), problematic);
    }

    @PostMapping("/reports/x")
    public FiscalReportResponseDto printXReport(@RequestBody(required = false) ModeRequest body) {
        XReport report = posOps.generateXReport(body != null ? body.mode() : null);
        return new FiscalReportResponseDto(dtoMapper.toFiscalReportDto(report), posOps.getLastPrintedFile());
    }

    @PostMapping("/reports/z")
    public FiscalReportResponseDto printZReport(@RequestBody(required = false) ModeRequest body) {
        ZReport report = posOps.generateZReport(body != null ? body.mode() : null);
        return new FiscalReportResponseDto(dtoMapper.toFiscalReportDto(report), posOps.getLastPrintedFile());
    }

    @GetMapping("/reports")
    public List<FiscalReportDto> listReports() {
        return posOps.findAllFiscalReports().stream().map(dtoMapper::toFiscalReportDto).toList();
    }

    @PostMapping("/prro/simulate-failure")
    public Map<String, Boolean> togglePrroFailure(@RequestBody ToggleRequest body) {
        fiscalGateway.setSimulateFailure(body.enabled());
        return Map.of("simulateFailure", fiscalGateway.isSimulateFailure());
    }

    @PostMapping("/terminal/simulate-decline")
    public Map<String, Boolean> toggleTerminalDecline(@RequestBody ToggleRequest body) {
        bankTerminal.setSimulateDecline(body.enabled());
        return Map.of("simulateDecline", bankTerminal.isSimulateDecline());
    }

    private PosStateDto snapshotState() {
        return new PosStateDto(
                posOps.getActiveMode(),
                dtoMapper.toCashRegisterDto(posOps.getCashierRegister()),
                dtoMapper.toCashRegisterDto(posOps.getSelfServiceRegister()),
                dtoMapper.toShiftDto(posOps.findActiveShift()),
                fiscalGateway.isSimulateFailure(),
                bankTerminal.isSimulateDecline(),
                posOps.getLastPrintedFile()
        );
    }
}
