package com.accountingsystem.pos.service;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.RegularProduct;
import com.accountingsystem.integration.fiscal.TaxServicePRRO;
import com.accountingsystem.integration.hardware.BankPOSTerminal;
import com.accountingsystem.integration.hardware.BarcodeScanner;
import com.accountingsystem.integration.hardware.ReceiptPrinter;
import com.accountingsystem.pos.IPOSOperations;
import com.accountingsystem.pos.domain.CashDenomination;
import com.accountingsystem.pos.domain.CashierCashRegister;
import com.accountingsystem.pos.domain.PaymentType;
import com.accountingsystem.pos.domain.Receipt;
import com.accountingsystem.pos.domain.ReceiptStatus;
import com.accountingsystem.pos.domain.RegisterMode;
import com.accountingsystem.pos.domain.SelfServiceCashRegister;
import com.accountingsystem.pos.domain.Shift;
import com.accountingsystem.pos.domain.TerminalState;
import com.accountingsystem.pos.domain.ZReport;
import com.accountingsystem.pos.repository.CashRegisterRepository;
import com.accountingsystem.pos.repository.CashierCashRegisterRepository;
import com.accountingsystem.pos.repository.FiscalReportRepository;
import com.accountingsystem.pos.repository.ReceiptRepository;
import com.accountingsystem.pos.repository.SelfServiceCashRegisterRepository;
import com.accountingsystem.pos.repository.ShiftRepository;
import com.accountingsystem.pos.repository.XReportRepository;
import com.accountingsystem.pos.repository.ZReportRepository;
import com.accountingsystem.users.ILoyaltyService;
import com.accountingsystem.users.IUserAccess;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import com.accountingsystem.warehouse.IInventoryDeduction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class PosFiscalPrroAndZReportTest {

    @Mock
    private CashierCashRegisterRepository cashierRegisterRepository;
    @Mock
    private SelfServiceCashRegisterRepository selfServiceRegisterRepository;
    @Mock
    private CashRegisterRepository cashRegisterRepository;
    @Mock
    private ReceiptRepository receiptRepository;
    @Mock
    private ShiftRepository shiftRepository;
    @Mock
    private FiscalReportRepository fiscalReportRepository;
    @Mock
    private XReportRepository xReportRepository;
    @Mock
    private ZReportRepository zReportRepository;
    @Mock
    private IProductCatalog productCatalog;
    @Mock
    private IInventoryDeduction inventoryDeduction;
    @Mock
    private IUserAccess userAccess;
    @Mock
    private ILoyaltyService loyaltyService;
    @Mock
    private ReceiptPrinter receiptPrinter;

    private TaxServicePRRO taxServicePRRO;
    private POSOperationsService posService;
    private CashierCashRegister cashierRegister;
    private SelfServiceCashRegister selfServiceRegister;
    private Shift openShift;
    private Employee admin;

    @BeforeEach
    void setUp() {
        taxServicePRRO = new TaxServicePRRO(false);
        posService = new POSOperationsService(
                cashierRegisterRepository,
                selfServiceRegisterRepository,
                cashRegisterRepository,
                receiptRepository,
                shiftRepository,
                fiscalReportRepository,
                xReportRepository,
                zReportRepository,
                productCatalog,
                inventoryDeduction,
                userAccess,
                loyaltyService,
                taxServicePRRO,
                new BarcodeScanner(),
                new BankPOSTerminal(),
                receiptPrinter,
                new TerminalStateMachine()
        );

        cashierRegister = new CashierCashRegister();
        cashierRegister.setId(1L);
        cashierRegister.setMode(RegisterMode.CASHIER_MODE);
        cashierRegister.setTerminalState(TerminalState.CASHIER_MODE);

        selfServiceRegister = new SelfServiceCashRegister();
        selfServiceRegister.setId(2L);
        selfServiceRegister.setMode(RegisterMode.SELF_SERVICE_MODE);
        selfServiceRegister.setTerminalState(TerminalState.WAITING_FOR_CLIENT);

        openShift = new Shift();
        openShift.setId(7L);
        openShift.setEmployeeId(1L);
        openShift.setStartDateTime(LocalDateTime.now().minusHours(4));

        admin = new Employee();
        admin.setId(1L);
        admin.setName("Олександр Адміністратор");
        admin.setRole(EmployeeRole.ADMIN);

        lenient().when(cashierRegisterRepository.findAll()).thenReturn(List.of(cashierRegister));
        lenient().when(selfServiceRegisterRepository.findAll()).thenReturn(List.of(selfServiceRegister));
        lenient().when(shiftRepository.findFirstByEndDateTimeIsNullOrderByStartDateTimeDesc())
                .thenReturn(Optional.of(openShift));
        lenient().when(shiftRepository.findById(7L)).thenReturn(Optional.of(openShift));
        lenient().when(shiftRepository.save(any(Shift.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(receiptRepository.save(any(Receipt.class))).thenAnswer(inv -> {
            Receipt r = inv.getArgument(0);
            if (r.getId() == null) {
                r.setId(501L);
            }
            return r;
        });
        lenient().when(zReportRepository.save(any(ZReport.class))).thenAnswer(inv -> {
            ZReport z = inv.getArgument(0);
            z.setId(99L);
            return z;
        });
    }

    @Test
    @DisplayName("TaxServicePRRO: при збої мережі чек отримує статус UNFISCALIZED_SUCCESS і може бути дофіскалізований адміном")
    void prroFailureProducesUnfiscalizedSuccessAndSupportsLaterFiscalization() {
        RegularProduct milk = new RegularProduct();
        milk.setId(1L);
        milk.setBarcode("4820001000011");
        milk.setName("Молоко");
        milk.setCategory(ProductCategory.DAIRY);
        milk.setSellingPrice(new BigDecimal("45.00"));
        milk.setStockQuantity(10f);

        when(productCatalog.findSellableByBarcode("4820001000011")).thenReturn(Optional.of(milk));
        when(inventoryDeduction.checkIngredientsAvailability(any(), anyFloat())).thenReturn(true);
        when(userAccess.findEmployeeById(1L)).thenReturn(Optional.of(admin));

        // Simulate PRRO outage
        taxServicePRRO.setSimulateFailure(true);
        posService.scanProduct(RegisterMode.CASHIER_MODE, "4820001000011");
        Receipt offlineReceipt = posService.processPayment(
                RegisterMode.CASHIER_MODE, PaymentType.CARD, new BigDecimal("45.00"));

        assertEquals(ReceiptStatus.UNFISCALIZED_SUCCESS, offlineReceipt.getReceiptStatus());
        assertEquals("OFFLINE-UNFISCALIZED", offlineReceipt.getFiscalNumber());
        verify(inventoryDeduction, times(1)).deductSoldItem(milk, 1.0f);

        // Restore PRRO and re-fiscalize via overrideReceiptStatus -> no duplicate stock deduction
        taxServicePRRO.setSimulateFailure(false);
        when(receiptRepository.findById(offlineReceipt.getId())).thenReturn(Optional.of(offlineReceipt));

        Receipt fiscalized = posService.overrideReceiptStatus(offlineReceipt.getId(), ReceiptStatus.PAID, admin);
        assertEquals(ReceiptStatus.PAID, fiscalized.getReceiptStatus());
        assertTrue(fiscalized.getFiscalNumber().startsWith("PRRO-"));
        verify(inventoryDeduction, times(1)).deductSoldItem(milk, 1.0f);
    }

    @Test
    @DisplayName("Інкасація CashDenomination та ZReport: звіряє купюри, формує підсумки й обнуляє каси (zeroOutRegister)")
    void cashReconciliationAndZReportZeroOutRegisters() {
        cashierRegister.setCurrentCashBalance(new BigDecimal("750.00"));
        cashierRegister.setCurrentCardBalance(new BigDecimal("250.00"));
        cashierRegister.setDayRevenue(new BigDecimal("1000.00"));
        selfServiceRegister.setCurrentCardBalance(new BigDecimal("300.00"));
        selfServiceRegister.setDayRevenue(new BigDecimal("300.00"));

        // 1x500 + 1x200 + 1x50 = 750.00 UAH -> balanced!
        List<CashDenomination> balancedBills = List.of(
                new CashDenomination(new BigDecimal("500"), 1),
                new CashDenomination(new BigDecimal("200"), 1),
                new CashDenomination(new BigDecimal("50"), 1)
        );
        IPOSOperations.CashReconciliation rec = posService.reconcileCashDetailed(balancedBills);
        assertTrue(rec.balanced());
        assertEquals(new BigDecimal("750.00"), rec.actualCash());
        assertEquals(new BigDecimal("0.00"), rec.difference());

        // Mock shift receipts for Z-Report totals (750 cash + 550 card = 1300 total)
        Receipt rCash = new Receipt();
        rCash.setReceiptStatus(ReceiptStatus.PAID);
        rCash.setPaymentType(PaymentType.CASH);
        rCash.setTotalPrice(new BigDecimal("750.00"));

        Receipt rCard = new Receipt();
        rCard.setReceiptStatus(ReceiptStatus.PAID);
        rCard.setPaymentType(PaymentType.CARD);
        rCard.setTotalPrice(new BigDecimal("550.00"));

        when(receiptRepository.findByCreatingTimeBetweenOrderByCreatingTimeDesc(any(), any()))
                .thenReturn(List.of(rCash, rCard));
        when(shiftRepository.findByEndDateTimeIsNull()).thenReturn(List.of(openShift));

        // 1. Closing a cashier shift must NOT generate a Z-Report or zero out daily counters
        Shift closed = posService.closeShift(7L, balancedBills);
        assertNotNull(closed.getEndDateTime());
        assertEquals(new BigDecimal("1000.00"), cashierRegister.getDayRevenue());
        assertEquals(TerminalState.LOCKED_SHIFT_CLOSED, cashierRegister.getTerminalState());
        verify(receiptPrinter, never()).printFiscalReport(any(ZReport.class));

        // 2. Generating a Z-Report closes the trading day and zeroes out both registers
        ZReport zReport = posService.generateZReport(RegisterMode.CASHIER_MODE);
        assertNotNull(zReport);
        assertEquals(new BigDecimal("0.00"), cashierRegister.getDayRevenue());
        assertEquals(new BigDecimal("0.00"), cashierRegister.getCurrentCashBalance());
        assertEquals(new BigDecimal("0.00"), cashierRegister.getCurrentCardBalance());
        assertEquals(TerminalState.LOCKED_SHIFT_CLOSED, cashierRegister.getTerminalState());

        assertEquals(new BigDecimal("0.00"), selfServiceRegister.getDayRevenue());
        assertEquals(new BigDecimal("0.00"), selfServiceRegister.getCurrentCardBalance());
        assertEquals(TerminalState.LOCKED_SHIFT_CLOSED, selfServiceRegister.getTerminalState());
        verify(receiptPrinter, times(1)).printFiscalReport(any(ZReport.class));
    }
}
