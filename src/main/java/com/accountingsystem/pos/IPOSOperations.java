package com.accountingsystem.pos;

import com.accountingsystem.pos.domain.CashDenomination;
import com.accountingsystem.pos.domain.CashOperation;
import com.accountingsystem.pos.domain.CashRegister;
import com.accountingsystem.pos.domain.CashierCashRegister;
import com.accountingsystem.pos.domain.FiscalReport;
import com.accountingsystem.pos.domain.PaymentType;
import com.accountingsystem.pos.domain.Receipt;
import com.accountingsystem.pos.domain.ReceiptStatus;
import com.accountingsystem.pos.domain.RegisterMode;
import com.accountingsystem.pos.domain.SelfServiceCashRegister;
import com.accountingsystem.pos.domain.Shift;
import com.accountingsystem.pos.domain.XReport;
import com.accountingsystem.pos.domain.ZReport;
import com.accountingsystem.users.domain.Employee;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Provided interface of POSAndFiscalModule (Component Diagram).
 */
public interface IPOSOperations {
    Shift openShift(Employee employee);

    Shift closeShift(Long shiftId, List<CashDenomination> denominations);

    Shift editShiftTime(Long shiftId, LocalDateTime newStart, LocalDateTime newEnd);

    CashRegister switchMode(RegisterMode mode);

    CashRegister getActiveRegister();

    Receipt startCustomerService(RegisterMode mode);

    Receipt scanProduct(RegisterMode mode, String barcode);

    Receipt scanProduct(RegisterMode mode, String barcode, String exciseStamp, BigDecimal selectedExcisePrice);

    Receipt scanProduct(RegisterMode mode, String barcode, String exciseStamp, BigDecimal selectedExcisePrice, List<String> sauces);

    Receipt authorizeEmployeeOnRegister(RegisterMode mode, String badgeBarcode, boolean approveAge, boolean enterCashierMode);

    Receipt exitServiceMenu(RegisterMode mode);

    Receipt stornoItem(RegisterMode mode, Long productId);

    Receipt changeItemQuantity(RegisterMode mode, Long productId, float quantity);

    Receipt applyLoyaltyCard(RegisterMode mode, String phoneOrBarcode);

    Receipt processPayment(RegisterMode mode, PaymentType paymentType, BigDecimal amount);

    Receipt cancelActiveReceipt(RegisterMode mode);

    // ----- Postponed receipts -----
    Receipt postponeReceipt(Long receiptId);

    List<Receipt> findPostponedReceipts();

    Receipt resumeReceipt(Long receiptId, RegisterMode mode);

    // ----- Service cash operations, returns & admin encashment -----
    CashOperation cashIn(BigDecimal amount, String comment, Employee employee);

    CashOperation cashOut(BigDecimal amount, String comment, Employee employee);

    Receipt processReturn(Long receiptId, Map<Long, Float> itemsToReturn, String reason, Employee employee);

    CashOperation performEncashment(List<CashDenomination> denominations, String comment, Employee admin);

    CashOperation performEncashment(List<CashDenomination> denominations, BigDecimal manualAmount, String comment, Employee admin);

    List<CashOperation> findAllCashOperations();

    List<CashOperation> findEncashments();

    // ----- Problematic receipts pre-Z-Report check & resolution -----
    List<Receipt> findProblematicReceipts();

    Receipt fiscalizeProblematicReceipt(Long receiptId, Employee actor);

    Receipt voidProblematicReceipt(Long receiptId, Employee actor);

    Receipt overrideReceiptStatus(Long receiptId, ReceiptStatus status, Employee employee);

    List<Receipt> checkReceipts();

    XReport generateXReport(RegisterMode mode);

    ZReport generateZReport(RegisterMode mode);

    BigDecimal reconcileCash(List<CashDenomination> denominations);

    Shift findActiveShift();

    List<Shift> findAllShifts();

    List<FiscalReport> findAllFiscalReports();

    CashRegister getRegister(RegisterMode mode);

    CashierCashRegister getCashierRegister();

    SelfServiceCashRegister getSelfServiceRegister();

    CashReconciliation reconcileCashDetailed(List<CashDenomination> denominations);

    String getLastPrintedFile();

    RegisterMode getActiveMode();

    void returnToSelfServiceMode();

    record CashReconciliation(BigDecimal expectedCash, BigDecimal actualCash, BigDecimal difference, boolean balanced) {
    }
}
