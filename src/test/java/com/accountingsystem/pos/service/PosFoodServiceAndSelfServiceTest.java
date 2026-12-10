package com.accountingsystem.pos.service;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.AgeRestricted;
import com.accountingsystem.catalog.domain.AlcoProduct;
import com.accountingsystem.catalog.domain.FoodServiceProduct;
import com.accountingsystem.catalog.domain.Ingredient;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.TobaccoProduct;
import com.accountingsystem.integration.fiscal.IFiscalGateway;
import com.accountingsystem.integration.hardware.BankPOSTerminal;
import com.accountingsystem.integration.hardware.BarcodeScanner;
import com.accountingsystem.integration.hardware.ReceiptPrinter;
import com.accountingsystem.pos.domain.CashierCashRegister;
import com.accountingsystem.pos.domain.PaymentType;
import com.accountingsystem.pos.domain.Receipt;
import com.accountingsystem.pos.domain.ReceiptStatus;
import com.accountingsystem.pos.domain.RegisterMode;
import com.accountingsystem.pos.domain.SelfServiceCashRegister;
import com.accountingsystem.pos.domain.Shift;
import com.accountingsystem.pos.domain.TerminalState;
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
import com.accountingsystem.warehouse.domain.Warehouse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class PosFoodServiceAndSelfServiceTest {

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
    private IUserAccess userAccess;
    @Mock
    private ILoyaltyService loyaltyService;
    @Mock
    private IFiscalGateway fiscalGateway;
    @Mock
    private ReceiptPrinter receiptPrinter;

    private Warehouse warehouse;
    private POSOperationsService posService;
    private CashierCashRegister cashierRegister;
    private SelfServiceCashRegister selfServiceRegister;
    private Shift openShift;
    private Employee cashier;

    @BeforeEach
    void setUp() {
        warehouse = new Warehouse();
        warehouse.setId(1L);

        // Delegate IInventoryDeduction calls directly to the domain Warehouse logic
        var deductionAdapter = new com.accountingsystem.warehouse.IInventoryDeduction() {
            @Override
            public boolean checkIngredientsAvailability(com.accountingsystem.catalog.domain.Product product) {
                return warehouse.checkIngredientsAvailability(product);
            }

            @Override
            public boolean checkIngredientsAvailability(com.accountingsystem.catalog.domain.Product product, float quantity) {
                if (product instanceof FoodServiceProduct food) {
                    return food.checkIngredientsAvailability(quantity);
                }
                return product.getStockQuantity() >= quantity;
            }

            @Override
            public void deductSoldItems(List<com.accountingsystem.catalog.domain.Sellable> productList) {
                warehouse.deductSoldItems(productList);
            }

            @Override
            public void deductSoldItem(com.accountingsystem.catalog.domain.Sellable product, float quantity) {
                warehouse.deductSingleSellable(product, quantity);
            }

            @Override
            public void restoreSoldItem(com.accountingsystem.catalog.domain.Sellable product, float quantity) {
            }
        };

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
                deductionAdapter,
                userAccess,
                loyaltyService,
                fiscalGateway,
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
        openShift.setId(10L);
        openShift.setEmployeeId(5L);
        openShift.setStartDateTime(LocalDateTime.now().minusHours(1));

        cashier = new Employee();
        cashier.setId(5L);
        cashier.setName("Ірина Касир");
        cashier.setRole(EmployeeRole.CASHIER);
        cashier.setBadgeBarcode("EMP-CASH-001");

        lenient().when(shiftRepository.findFirstByEndDateTimeIsNullOrderByStartDateTimeDesc())
                .thenReturn(Optional.of(openShift));
        lenient().when(cashierRegisterRepository.findAll()).thenReturn(List.of(cashierRegister));
        lenient().when(selfServiceRegisterRepository.findAll()).thenReturn(List.of(selfServiceRegister));
        lenient().when(receiptRepository.save(any(Receipt.class))).thenAnswer(inv -> {
            Receipt r = inv.getArgument(0);
            if (r.getId() == null) {
                r.setId(100L);
            }
            return r;
        });
    }

    @Test
    @DisplayName("FoodServiceProduct: перевіряє наявність інгредієнтів і списує їх масу після оплати чека")
    void foodServiceSaleChecksAndDeductsIngredients() {
        Ingredient bun = new Ingredient();
        bun.setId(11L);
        bun.setName("Булочка");
        bun.setMass(60);
        bun.setStockQuantity(150f); // Enough for 2 portions (120g), not 3 (180g)

        Ingredient sausage = new Ingredient();
        sausage.setId(12L);
        sausage.setName("Сосиска");
        sausage.setMass(80);
        sausage.setStockQuantity(200f);

        FoodServiceProduct hotDog = new FoodServiceProduct();
        hotDog.setId(20L);
        hotDog.setBarcode("4820006000016");
        hotDog.setName("Хот-дог Класичний");
        hotDog.setCategory(ProductCategory.FAST_FOOD);
        hotDog.setSellingPrice(new BigDecimal("65.00"));
        hotDog.setIngredientList(List.of(bun, sausage));

        when(productCatalog.findSellableByBarcode("4820006000016")).thenReturn(Optional.of(hotDog));
        when(userAccess.findEmployeeById(5L)).thenReturn(Optional.of(cashier));
        when(fiscalGateway.fiscalizeReceipt(anyLong(), any(), anyString()))
                .thenReturn(new IFiscalGateway.FiscalResult(true, "PRRO-001", "OK"));
        when(receiptPrinter.printReceipt(any())).thenReturn("receipt_100.pdf");

        // Scan 2 hot-dogs -> succeeds
        posService.scanProduct(RegisterMode.CASHIER_MODE, "4820006000016");
        Receipt active = posService.scanProduct(RegisterMode.CASHIER_MODE, "4820006000016");
        assertEquals(new BigDecimal("130.00"), active.getTotalPrice());

        // 3rd hot-dog exceeds bun stock (needs 180g > 150g) -> rejected!
        assertThrows(IllegalStateException.class,
                () -> posService.scanProduct(RegisterMode.CASHIER_MODE, "4820006000016"));

        // Pay by cash (200 UAH -> 70 UAH change) -> deducts 2 * 60g = 120g bun and 2 * 80g = 160g sausage
        Receipt paid = posService.processPayment(RegisterMode.CASHIER_MODE, PaymentType.CASH, new BigDecimal("200.00"));
        assertEquals(ReceiptStatus.PAID, paid.getReceiptStatus());
        assertEquals(new BigDecimal("70.00"), paid.getChangeAmount());
        assertEquals(30f, bun.getStockQuantity(), 0.001f);
        assertEquals(40f, sausage.getStockQuantity(), 0.001f);
    }

    @Test
    @DisplayName("SelfServiceCashRegister: блокує 18+ товари до scanUser та забороняє оплату CASH")
    void selfServiceBlocksAgeRestrictedAndCashPaymentUntilEmployeeApproval() {
        AlcoProduct beer = new AlcoProduct();
        beer.setId(30L);
        beer.setBarcode("4820004000012");
        beer.setName("Пиво 0.5л");
        beer.setCategory(ProductCategory.ALCOHOL);
        beer.setSellingPrice(new BigDecimal("36.00"));
        beer.setStockQuantity(20f);
        beer.setExcise("ALC-001");

        TobaccoProduct tobacco = new TobaccoProduct();
        tobacco.setId(31L);
        tobacco.setBarcode("4820005000019");
        tobacco.setName("Тютюнові вироби");
        tobacco.setCategory(ProductCategory.TABACCO);
        tobacco.setSellingPrice(new BigDecimal("118.00"));
        tobacco.setStockQuantity(15f);
        tobacco.setExciseDuty(12.5f);

        when(productCatalog.findSellableByBarcode("4820004000012")).thenReturn(Optional.of(beer));
        when(productCatalog.findSellableByBarcode("4820005000019")).thenReturn(Optional.of(tobacco));
        when(userAccess.findEmployeeByBadgeBarcode("EMP-CASH-001")).thenReturn(Optional.of(cashier));
        when(userAccess.hasRole(cashier, EmployeeRole.CASHIER)).thenReturn(true);
        when(userAccess.findEmployeeById(5L)).thenReturn(Optional.of(cashier));
        when(fiscalGateway.fiscalizeReceipt(anyLong(), any(), anyString()))
                .thenReturn(new IFiscalGateway.FiscalResult(true, "PRRO-SELF-1", "OK"));

        // 1. Scan alcohol on self-service -> transitions to WAITING_18_PLUS_APPROVAL, receipt stays empty
        Receipt draft = posService.scanProduct(RegisterMode.SELF_SERVICE_MODE, "4820004000012");
        assertEquals(TerminalState.WAITING_18_PLUS_APPROVAL, selfServiceRegister.getTerminalState());
        assertEquals("4820004000012", selfServiceRegister.getPendingRestrictedBarcode());
        assertTrue(draft.getProductList().isEmpty());

        // 2. Cashier approves 18+ with badge -> adds beer & unlocks subsequent AgeRestricted (TABACCO) for this receipt
        Receipt afterApproval = posService.authorizeEmployeeOnRegister(
                RegisterMode.SELF_SERVICE_MODE, "EMP-CASH-001", true, false);
        assertEquals(TerminalState.SCANNING_ITEMS, selfServiceRegister.getTerminalState());
        assertTrue(selfServiceRegister.isAgeApproved());
        assertEquals(1, afterApproval.getProductList().size());

        posService.scanProduct(RegisterMode.SELF_SERVICE_MODE, "4820005000019");
        assertEquals(2, selfServiceRegister.getReceipt().getProductList().size());

        // 3. Cash payment on SelfServiceCashRegister MUST be rejected
        assertThrows(IllegalStateException.class, () -> posService.processPayment(
                RegisterMode.SELF_SERVICE_MODE, PaymentType.CASH, new BigDecimal("200.00")));

        // 4. Card payment succeeds and resets ageApproved + returns register to WAITING_FOR_CLIENT
        Receipt paid = posService.processPayment(
                RegisterMode.SELF_SERVICE_MODE, PaymentType.CARD, new BigDecimal("154.00"));
        assertEquals(ReceiptStatus.PAID, paid.getReceiptStatus());
        assertFalse(selfServiceRegister.isAgeApproved());
        assertEquals(TerminalState.WAITING_FOR_CLIENT, selfServiceRegister.getTerminalState());
    }
}
