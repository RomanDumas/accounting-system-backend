package com.accountingsystem.pos.service;

import com.accountingsystem.catalog.IProductCatalog;
import com.accountingsystem.catalog.domain.AgeRestricted;
import com.accountingsystem.catalog.domain.AlcoProduct;
import com.accountingsystem.catalog.domain.FoodServiceProduct;
import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.ProductCategory;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.catalog.domain.TobaccoProduct;
import com.accountingsystem.integration.fiscal.IFiscalGateway;
import com.accountingsystem.integration.hardware.BankPOSTerminal;
import com.accountingsystem.integration.hardware.BarcodeScanner;
import com.accountingsystem.integration.hardware.ReceiptPrinter;
import com.accountingsystem.pos.IPOSOperations;
import com.accountingsystem.pos.domain.CashDenomination;
import com.accountingsystem.pos.domain.CashOperation;
import com.accountingsystem.pos.domain.CashOperationType;
import com.accountingsystem.pos.domain.CashRegister;
import com.accountingsystem.pos.domain.CashierCashRegister;
import com.accountingsystem.pos.domain.FiscalReport;
import com.accountingsystem.pos.domain.PaymentType;
import com.accountingsystem.pos.domain.Receipt;
import com.accountingsystem.pos.domain.ReceiptItem;
import com.accountingsystem.pos.domain.ReceiptStatus;
import com.accountingsystem.pos.domain.RegisterMode;
import com.accountingsystem.pos.domain.SelfServiceCashRegister;
import com.accountingsystem.pos.domain.Shift;
import com.accountingsystem.pos.domain.TerminalState;
import com.accountingsystem.pos.domain.XReport;
import com.accountingsystem.pos.domain.ZReport;
import com.accountingsystem.pos.repository.CashOperationRepository;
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
import com.accountingsystem.users.domain.Client;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;
import com.accountingsystem.warehouse.IInventoryDeduction;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/**
 * POSAndFiscalModule service implementing {@link IPOSOperations} with full State Machine,
 * Sequence Diagram checkout flow, postponed receipts, returns, cash drawer ops, admin encashment,
 * pre-Z-report problematic receipt blocking, PRRO fiscalization, and PDF printing.
 */
@Slf4j
@Service
@Transactional
public class POSOperationsService implements IPOSOperations {

    private static final BigDecimal VAT_DIVISOR = new BigDecimal("6.00");
    private static final Set<ReceiptStatus> PROBLEMATIC_STATUSES = EnumSet.of(
            ReceiptStatus.UNFISCALIZED_SUCCESS,
            ReceiptStatus.DRAFT,
            ReceiptStatus.POSTPONED
    );

    private final CashierCashRegisterRepository cashierRegisterRepository;
    private final SelfServiceCashRegisterRepository selfServiceRegisterRepository;
    private final CashRegisterRepository cashRegisterRepository;
    private final ReceiptRepository receiptRepository;
    private final ShiftRepository shiftRepository;
    private final FiscalReportRepository fiscalReportRepository;
    private final XReportRepository xReportRepository;
    private final ZReportRepository zReportRepository;
    private final IProductCatalog productCatalog;
    private final IInventoryDeduction inventoryDeduction;
    private final IUserAccess userAccess;
    private final ILoyaltyService loyaltyService;
    private final IFiscalGateway fiscalGateway;
    private final BarcodeScanner barcodeScanner;
    private final BankPOSTerminal bankPOSTerminal;
    private final ReceiptPrinter receiptPrinter;
    private final TerminalStateMachine stateMachine;
    private final CashOperationRepository cashOperationRepository;

    private volatile RegisterMode activeMode = RegisterMode.CASHIER_MODE;
    private volatile String lastPrintedFile;
    private volatile String pendingSelfServiceExciseStamp;
    private volatile BigDecimal pendingSelfServiceExcisePrice;

    @Autowired
    public POSOperationsService(CashierCashRegisterRepository cashierRegisterRepository,
                                SelfServiceCashRegisterRepository selfServiceRegisterRepository,
                                CashRegisterRepository cashRegisterRepository,
                                ReceiptRepository receiptRepository,
                                ShiftRepository shiftRepository,
                                FiscalReportRepository fiscalReportRepository,
                                XReportRepository xReportRepository,
                                ZReportRepository zReportRepository,
                                IProductCatalog productCatalog,
                                IInventoryDeduction inventoryDeduction,
                                IUserAccess userAccess,
                                ILoyaltyService loyaltyService,
                                IFiscalGateway fiscalGateway,
                                BarcodeScanner barcodeScanner,
                                BankPOSTerminal bankPOSTerminal,
                                ReceiptPrinter receiptPrinter,
                                TerminalStateMachine stateMachine,
                                CashOperationRepository cashOperationRepository) {
        this.cashierRegisterRepository = cashierRegisterRepository;
        this.selfServiceRegisterRepository = selfServiceRegisterRepository;
        this.cashRegisterRepository = cashRegisterRepository;
        this.receiptRepository = receiptRepository;
        this.shiftRepository = shiftRepository;
        this.fiscalReportRepository = fiscalReportRepository;
        this.xReportRepository = xReportRepository;
        this.zReportRepository = zReportRepository;
        this.productCatalog = productCatalog;
        this.inventoryDeduction = inventoryDeduction;
        this.userAccess = userAccess;
        this.loyaltyService = loyaltyService;
        this.fiscalGateway = fiscalGateway;
        this.barcodeScanner = barcodeScanner;
        this.bankPOSTerminal = bankPOSTerminal;
        this.receiptPrinter = receiptPrinter;
        this.stateMachine = stateMachine;
        this.cashOperationRepository = cashOperationRepository;
    }

    public POSOperationsService(CashierCashRegisterRepository cashierRegisterRepository,
                                SelfServiceCashRegisterRepository selfServiceRegisterRepository,
                                CashRegisterRepository cashRegisterRepository,
                                ReceiptRepository receiptRepository,
                                ShiftRepository shiftRepository,
                                FiscalReportRepository fiscalReportRepository,
                                XReportRepository xReportRepository,
                                ZReportRepository zReportRepository,
                                IProductCatalog productCatalog,
                                IInventoryDeduction inventoryDeduction,
                                IUserAccess userAccess,
                                ILoyaltyService loyaltyService,
                                IFiscalGateway fiscalGateway,
                                BarcodeScanner barcodeScanner,
                                BankPOSTerminal bankPOSTerminal,
                                ReceiptPrinter receiptPrinter,
                                TerminalStateMachine stateMachine) {
        this(cashierRegisterRepository, selfServiceRegisterRepository, cashRegisterRepository,
                receiptRepository, shiftRepository, fiscalReportRepository, xReportRepository, zReportRepository,
                productCatalog, inventoryDeduction, userAccess, loyaltyService, fiscalGateway,
                barcodeScanner, bankPOSTerminal, receiptPrinter, stateMachine, null);
    }

    @Override
    public Shift openShift(Employee employee) {
        if (employee == null || !userAccess.hasRole(employee, EmployeeRole.CASHIER)) {
            throw new IllegalStateException("Відкрити зміну може лише працівник із роллю CASHIER або ADMIN");
        }
        if (shiftRepository.findFirstByEndDateTimeIsNullOrderByStartDateTimeDesc().isPresent()) {
            throw new IllegalStateException("У системі вже є активна відкрита зміна");
        }

        CashierCashRegister cashierRegister = getCashierRegister();
        SelfServiceCashRegister selfServiceRegister = getSelfServiceRegister();

        Shift shift = new Shift();
        shift.setEmployeeId(employee.getId());
        shift.setStartDateTime(LocalDateTime.now());
        shift.setCashRegister(cashierRegister);
        Shift savedShift = shiftRepository.save(shift);

        cashierRegister.setCurrentUser(employee.getName());
        if (cashierRegister.getTerminalState() != TerminalState.LOCKED_SHIFT_CLOSED) {
            cashierRegister.setTerminalState(TerminalState.LOCKED_SHIFT_CLOSED);
        }
        stateMachine.transition(cashierRegister, TerminalState.CASHIER_MODE);
        cashierRegisterRepository.save(cashierRegister);

        selfServiceRegister.setCurrentUser(employee.getName());
        selfServiceRegister.setAgeApproved(false);
        selfServiceRegister.setPendingRestrictedBarcode(null);
        if (selfServiceRegister.getTerminalState() != TerminalState.LOCKED_SHIFT_CLOSED) {
            selfServiceRegister.setTerminalState(TerminalState.LOCKED_SHIFT_CLOSED);
        }
        stateMachine.transition(selfServiceRegister, TerminalState.WAITING_FOR_CLIENT);
        selfServiceRegisterRepository.save(selfServiceRegister);

        log.info("Opened shift #{} by {} ({})", savedShift.getId(), employee.getName(), employee.getRole());
        return savedShift;
    }

    @Override
    public Shift closeShift(Long shiftId, List<CashDenomination> denominations) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new NoSuchElementException("Зміну #" + shiftId + " не знайдено"));
        if (shift.getEndDateTime() != null) {
            throw new IllegalStateException("Зміну #" + shiftId + " вже закрито");
        }

        if (denominations != null && !denominations.isEmpty()) {
            reconcileCash(denominations);
        }

        shift.setEndDateTime(LocalDateTime.now());
        Shift closed = shiftRepository.save(shift);

        CashierCashRegister cashierRegister = getCashierRegister();
        SelfServiceCashRegister selfServiceRegister = getSelfServiceRegister();
        stateMachine.transition(cashierRegister, TerminalState.LOCKED_SHIFT_CLOSED);
        stateMachine.transition(selfServiceRegister, TerminalState.LOCKED_SHIFT_CLOSED);
        selfServiceRegister.setAgeApproved(false);
        selfServiceRegister.setPendingRestrictedBarcode(null);
        cashierRegisterRepository.save(cashierRegister);
        selfServiceRegisterRepository.save(selfServiceRegister);

        log.info("Closed shift #{} (without Z-report; daily counters preserved)", closed.getId());
        return closed;
    }

    @Override
    public Shift editShiftTime(Long shiftId, LocalDateTime newStart, LocalDateTime newEnd) {
        Shift shift = shiftRepository.findById(shiftId)
                .orElseThrow(() -> new NoSuchElementException("Зміну #" + shiftId + " не знайдено"));
        if (newStart == null) {
            throw new IllegalArgumentException("Час початку зміни обов'язковий");
        }
        if (newEnd != null && newEnd.isBefore(newStart)) {
            throw new IllegalArgumentException("Час завершення зміни не може передувати початку");
        }
        shift.setStartDateTime(newStart);
        shift.setEndDateTime(newEnd);
        return shiftRepository.save(shift);
    }

    @Override
    public CashRegister switchMode(RegisterMode mode) {
        if (mode == null) {
            throw new IllegalArgumentException("Режим каси не може бути порожнім");
        }
        this.activeMode = mode;
        return getRegister(mode);
    }

    @Override
    public void returnToSelfServiceMode() {
        SelfServiceCashRegister selfService = getSelfServiceRegister();
        if (selfService.getTerminalState() == TerminalState.CASHIER_MODE
                || selfService.getTerminalState() == TerminalState.CASHIER_SERVICE_MENU) {
            stateMachine.transition(selfService, TerminalState.WAITING_FOR_CLIENT);
            selfServiceRegisterRepository.save(selfService);
        }
        this.activeMode = RegisterMode.SELF_SERVICE_MODE;
    }

    @Override
    public CashRegister getActiveRegister() {
        return getRegister(activeMode);
    }

    @Override
    public RegisterMode getActiveMode() {
        return activeMode;
    }

    @Override
    public Receipt startCustomerService(RegisterMode mode) {
        requireActiveShift();
        CashRegister register = getRegister(resolveMode(mode));
        if (register.getReceipt() != null && register.getReceipt().getReceiptStatus() == ReceiptStatus.DRAFT) {
            if (register.getTerminalState() != TerminalState.SCANNING_ITEMS
                    && register.getTerminalState() != TerminalState.WAITING_18_PLUS_APPROVAL) {
                stateMachine.transition(register, TerminalState.SCANNING_ITEMS);
                cashRegisterRepository.save(register);
            }
            return register.getReceipt();
        }
        Receipt receipt = new Receipt();
        receipt.setCreatingTime(LocalDateTime.now());
        receipt.setReceiptStatus(ReceiptStatus.DRAFT);
        receipt.setCashRegister(register);
        Receipt saved = receiptRepository.save(receipt);

        register.setReceipt(saved);
        if (register instanceof SelfServiceCashRegister selfService) {
            selfService.setAgeApproved(false);
            selfService.setPendingRestrictedBarcode(null);
        }
        stateMachine.transition(register, TerminalState.SCANNING_ITEMS);
        cashRegisterRepository.save(register);
        return saved;
    }

    @Override
    public Receipt scanProduct(RegisterMode mode, String barcode) {
        return scanProduct(mode, barcode, null, null);
    }

    @Override
    public Receipt scanProduct(RegisterMode mode, String barcode, String exciseStamp, BigDecimal selectedExcisePrice) {
        return scanProduct(mode, barcode, exciseStamp, selectedExcisePrice, null);
    }

    @Override
    public Receipt scanProduct(RegisterMode mode, String barcode, String exciseStamp,
                               BigDecimal selectedExcisePrice, List<String> sauces) {
        requireActiveShift();
        RegisterMode targetMode = resolveMode(mode);
        CashRegister register = getRegister(targetMode);
        if (register.getTerminalState() == TerminalState.WAITING_18_PLUS_APPROVAL) {
            throw new IllegalStateException("Очікується підтвердження 18+ працівником перед наступним скануванням");
        }

        Receipt receipt = register.getReceipt();
        if (receipt == null || receipt.getReceiptStatus() != ReceiptStatus.DRAFT) {
            receipt = startCustomerService(targetMode);
            register = getRegister(targetMode);
        }

        String normalized = barcodeScanner.scan(barcode);
        Sellable sellable = productCatalog.findSellableByBarcode(normalized)
                .orElseThrow(() -> new NoSuchElementException("Товар зі штрихкодом " + normalized + " не знайдено"));

        Product productEntity = (Product) Hibernate.unproxy(sellable);
        Sellable realSellable = (Sellable) productEntity;

        float existingQty = receipt.quantityOf(productEntity.getId());
        float nextQty = existingQty + Receipt.scanIncrement(realSellable);
        if (!inventoryDeduction.checkIngredientsAvailability(productEntity, nextQty)) {
            throw new IllegalStateException("Недостатньо залишків або інгредієнтів для «" + productEntity.getName() + "»");
        }

        if (register instanceof SelfServiceCashRegister selfService
                && realSellable instanceof AgeRestricted
                && !selfService.isAgeApproved()) {
            selfService.setPendingRestrictedBarcode(realSellable.getBarcode());
            this.pendingSelfServiceExciseStamp = (exciseStamp != null && !exciseStamp.isBlank()) ? exciseStamp.trim() : null;
            this.pendingSelfServiceExcisePrice = selectedExcisePrice != null
                    ? selectedExcisePrice.setScale(2, RoundingMode.HALF_UP) : null;
            stateMachine.transition(selfService, TerminalState.WAITING_18_PLUS_APPROVAL);
            selfServiceRegisterRepository.save(selfService);
            log.info("SelfServiceCashRegister paused for 18+ approval on barcode {}", realSellable.getBarcode());
            return receipt;
        }

        BigDecimal overridePrice = null;
        String cleanStamp = (exciseStamp != null && !exciseStamp.isBlank()) ? exciseStamp.trim() : null;
        String itemOptions = null;

        if (realSellable instanceof AlcoProduct) {
            if (cleanStamp == null) {
                throw new IllegalArgumentException("Для підакцизного алкоголю необхідно відсканувати акцизну марку");
            }
        } else if (realSellable instanceof TobaccoProduct tp && selectedExcisePrice != null) {
            if (selectedExcisePrice.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Акцизна ціна сигарет має бути більшою за 0");
            }
            BigDecimal chosenPrice = selectedExcisePrice.setScale(2, RoundingMode.HALF_UP);
            overridePrice = chosenPrice;
            List<BigDecimal> allowed = tp.getAvailableExcisePrices();
            if (!allowed.isEmpty() && allowed.stream().noneMatch(p -> p.compareTo(chosenPrice) == 0)) {
                log.info("Using custom tobacco MRC price {} for {}", chosenPrice, tp.getName());
            }
        } else if (realSellable instanceof FoodServiceProduct fsp) {
            StringBuilder opts = new StringBuilder();
            if (fsp.getPortionSize() != null && !fsp.getPortionSize().isBlank()) {
                opts.append(fsp.getPortionSize());
            }
            if (fsp.getModifierLabel() != null && !fsp.getModifierLabel().isBlank()) {
                if (!opts.isEmpty()) opts.append(" · ");
                opts.append(fsp.getModifierLabel());
            }
            if (sauces != null && !sauces.isEmpty()) {
                List<String> cleanSauces = sauces.stream()
                        .filter(s -> s != null && !s.isBlank())
                        .map(String::trim)
                        .toList();
                if (!cleanSauces.isEmpty()) {
                    if (!opts.isEmpty()) opts.append(" · ");
                    opts.append("Соуси: ").append(String.join(", ", cleanSauces));
                }
            }
            if (!opts.isEmpty()) {
                itemOptions = opts.toString();
            }
        }

        register.validateSellable(realSellable);
        receipt.addProduct(realSellable, overridePrice, cleanStamp, itemOptions);
        stateMachine.transition(register, TerminalState.SCANNING_ITEMS);
        Receipt saved = receiptRepository.save(receipt);
        cashRegisterRepository.save(register);
        return saved;
    }

    @Override
    public Receipt authorizeEmployeeOnRegister(RegisterMode mode, String badgeBarcode,
                                                 boolean approveAge, boolean enterCashierMode) {
        requireActiveShift();
        RegisterMode targetMode = resolveMode(mode);
        CashRegister register = getRegister(targetMode);

        String scannedBadge = barcodeScanner.scan(badgeBarcode);
        Employee employee = userAccess.findEmployeeByBadgeBarcode(scannedBadge)
                .orElseThrow(() -> new NoSuchElementException("Працівника зі штрихкодом бейджа " + scannedBadge + " не знайдено"));
        if (!userAccess.hasRole(employee, EmployeeRole.CASHIER)) {
            throw new IllegalStateException("Недостатньо прав працівника для розблокування меню");
        }

        register.scanUser(employee);

        if (register instanceof SelfServiceCashRegister selfService
                && selfService.getTerminalState() == TerminalState.WAITING_18_PLUS_APPROVAL) {
            String pendingBarcode = selfService.getPendingRestrictedBarcode();
            selfService.setPendingRestrictedBarcode(null);

            Receipt receipt = selfService.getReceipt();
            if (approveAge && pendingBarcode != null && receipt != null) {
                selfService.setAgeApproved(true);
                Sellable restricted = productCatalog.findSellableByBarcode(pendingBarcode)
                        .orElseThrow(() -> new NoSuchElementException("Товар " + pendingBarcode + " не знайдено"));
                Product productEntity = (Product) Hibernate.unproxy(restricted);
                receipt.addProduct((Sellable) productEntity,
                        this.pendingSelfServiceExcisePrice,
                        this.pendingSelfServiceExciseStamp,
                        null);
                receipt = receiptRepository.save(receipt);
            } else {
                selfService.setAgeApproved(false);
            }
            this.pendingSelfServiceExciseStamp = null;
            this.pendingSelfServiceExcisePrice = null;
            stateMachine.transition(selfService, TerminalState.SCANNING_ITEMS);
            selfServiceRegisterRepository.save(selfService);
            return receipt;
        }

        stateMachine.transition(register, TerminalState.CASHIER_SERVICE_MENU);
        if (enterCashierMode) {
            stateMachine.transition(register, TerminalState.CASHIER_MODE);
            this.activeMode = RegisterMode.CASHIER_MODE;
        }
        cashRegisterRepository.save(register);
        return register.getReceipt();
    }

    @Override
    public Receipt exitServiceMenu(RegisterMode mode) {
        CashRegister register = getRegister(resolveMode(mode));
        if (register.getTerminalState() != TerminalState.CASHIER_SERVICE_MENU) {
            return register.getReceipt();
        }
        boolean hasActiveReceipt = register.getReceipt() != null
                && register.getReceipt().getReceiptStatus() == ReceiptStatus.DRAFT;
        stateMachine.transition(register, hasActiveReceipt ? TerminalState.SCANNING_ITEMS : TerminalState.WAITING_FOR_CLIENT);
        cashRegisterRepository.save(register);
        return register.getReceipt();
    }

    @Override
    public Receipt stornoItem(RegisterMode mode, Long productId) {
        CashRegister register = getRegister(resolveMode(mode));
        Receipt receipt = requireDraftReceipt(register);
        Product product = productCatalog.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Товар #" + productId + " не знайдено"));
        if (!(product instanceof Sellable sellable)) {
            throw new IllegalArgumentException("Позиція #" + productId + " не є товаром чека");
        }
        register.storno(sellable);
        Receipt saved = receiptRepository.save(receipt);
        cashRegisterRepository.save(register);
        return saved;
    }

    @Override
    public Receipt changeItemQuantity(RegisterMode mode, Long productId, float quantity) {
        CashRegister register = getRegister(resolveMode(mode));
        Receipt receipt = requireDraftReceipt(register);
        Product product = productCatalog.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Товар #" + productId + " не знайдено"));
        if (quantity > 0 && !inventoryDeduction.checkIngredientsAvailability(product, quantity)) {
            throw new IllegalStateException("Недостатньо залишків або інгредієнтів для кількості " + quantity);
        }
        register.changeItemQuantity(product, quantity);
        Receipt saved = receiptRepository.save(receipt);
        cashRegisterRepository.save(register);
        return saved;
    }

    @Override
    public Receipt applyLoyaltyCard(RegisterMode mode, String phoneOrBarcode) {
        CashRegister register = getRegister(resolveMode(mode));
        Receipt receipt = requireDraftReceipt(register);
        Client client = loyaltyService.findClientByLoyalty(phoneOrBarcode)
                .orElseThrow(() -> new NoSuchElementException("Клієнта лояльності '" + phoneOrBarcode + "' не знайдено"));
        receipt.applyClientDiscount(client);
        return receiptRepository.save(receipt);
    }

    @Override
    public Receipt processPayment(RegisterMode mode, PaymentType paymentType, BigDecimal amount) {
        Shift shift = requireActiveShift();
        RegisterMode targetMode = resolveMode(mode);
        CashRegister register = getRegister(targetMode);
        Receipt receipt = requireDraftReceipt(register);
        if (receipt.getProductList().isEmpty()) {
            throw new IllegalStateException("Неможливо оплатити порожній чек");
        }
        if (paymentType == null) {
            throw new IllegalArgumentException("Оберіть спосіб оплати (CASH або CARD)");
        }
        if (register instanceof SelfServiceCashRegister && paymentType == PaymentType.CASH) {
            throw new IllegalStateException("На касі самообслуговування оплата готівкою заборонена");
        }

        for (ReceiptItem item : receipt.getProductList()) {
            Product product = (Product) Hibernate.unproxy(item.getProductEntity());
            if (!inventoryDeduction.checkIngredientsAvailability(product, item.getQuantity())) {
                throw new IllegalStateException("Недостатньо залишків для «" + product.getName() + "»");
            }
        }

        BigDecimal total = receipt.getTotalPrice();
        if (paymentType == PaymentType.CARD) {
            stateMachine.transition(register, TerminalState.PROCESSING_CARD_PAYMENT);
            boolean approved = bankPOSTerminal.processTransaction(total);
            if (!approved) {
                stateMachine.transition(register, TerminalState.SCANNING_ITEMS);
                cashRegisterRepository.save(register);
                throw new IllegalStateException("Оплату карткою відхилено банківським терміналом");
            }
        }

        register.processPayment(paymentType, amount);
        receipt.setPaymentType(paymentType);

        Employee employee = userAccess.findEmployeeById(shift.getEmployeeId()).orElse(null);
        IFiscalGateway.FiscalResult fiscalResult = fiscalGateway.fiscalizeReceipt(
                receipt.getId(), total, paymentType.name());
        if (fiscalResult.success()) {
            receipt.changeStatus(ReceiptStatus.PAID, employee);
            receipt.setFiscalNumber(fiscalResult.fiscalNumber());
        } else {
            receipt.changeStatus(ReceiptStatus.UNFISCALIZED_SUCCESS, employee);
            receipt.setFiscalNumber("OFFLINE-UNFISCALIZED");
        }

        for (ReceiptItem item : receipt.getProductList()) {
            inventoryDeduction.deductSoldItem(item.getProduct(), item.getQuantity());
        }
        if (receipt.getClient() != null) {
            loyaltyService.accruePoints(receipt.getClient(), total);
        }

        Receipt savedReceipt = receiptRepository.save(receipt);
        this.lastPrintedFile = receiptPrinter.printReceipt(savedReceipt);

        finishCustomerServiceOnRegister(register);

        log.info("Completed receipt #{} status={} total={} file={}",
                savedReceipt.getId(), savedReceipt.getReceiptStatus(), savedReceipt.getTotalPrice(), lastPrintedFile);
        return savedReceipt;
    }

    @Override
    public Receipt cancelActiveReceipt(RegisterMode mode) {
        RegisterMode targetMode = resolveMode(mode);
        CashRegister register = getRegister(targetMode);
        Receipt receipt = requireDraftReceipt(register);
        Shift shift = shiftRepository.findFirstByEndDateTimeIsNullOrderByStartDateTimeDesc().orElse(null);
        Employee employee = shift != null ? userAccess.findEmployeeById(shift.getEmployeeId()).orElse(null) : null;

        receipt.changeStatus(ReceiptStatus.CANCELLED, employee);
        Receipt saved = receiptRepository.save(receipt);
        finishCustomerServiceOnRegister(register);
        return saved;
    }

    // =====================================================================
    // Postponed receipts (POSTPONED)
    // =====================================================================

    @Override
    public Receipt postponeReceipt(Long receiptId) {
        Shift shift = requireActiveShift();
        Receipt receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new NoSuchElementException("Чек #" + receiptId + " не знайдено"));
        if (receipt.getReceiptStatus() != ReceiptStatus.DRAFT) {
            throw new IllegalStateException("Відкласти можна лише відкритий чек (DRAFT)");
        }
        if (receipt.getProductList().isEmpty()) {
            throw new IllegalStateException("Неможливо відкласти порожній чек");
        }
        Employee employee = userAccess.findEmployeeById(shift.getEmployeeId()).orElse(null);
        detachReceiptFromRegisters(receipt);
        receipt.changeStatus(ReceiptStatus.POSTPONED, employee);
        Receipt saved = receiptRepository.save(receipt);
        log.info("Postponed receipt #{}", saved.getId());
        return saved;
    }

    @Override
    public List<Receipt> findPostponedReceipts() {
        return receiptRepository.findByReceiptStatusOrderByCreatingTimeDesc(ReceiptStatus.POSTPONED);
    }

    @Override
    public Receipt resumeReceipt(Long receiptId, RegisterMode mode) {
        requireActiveShift();
        Receipt receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new NoSuchElementException("Чек #" + receiptId + " не знайдено"));
        if (receipt.getReceiptStatus() != ReceiptStatus.POSTPONED) {
            throw new IllegalStateException("Відновити можна лише відкладений чек (POSTPONED)");
        }

        CashRegister register = getRegister(resolveMode(mode));
        Receipt current = register.getReceipt();
        if (current != null && current.getReceiptStatus() == ReceiptStatus.DRAFT) {
            if (!current.getProductList().isEmpty()) {
                throw new IllegalStateException("На касі вже є відкритий непустий чек #"
                        + current.getId() + ". Завершіть або відкладіть його перед відновленням.");
            }
            current.setReceiptStatus(ReceiptStatus.CANCELLED);
            receiptRepository.save(current);
        }

        receipt.setReceiptStatus(ReceiptStatus.DRAFT);
        receipt.setCashRegister(register);
        Receipt saved = receiptRepository.save(receipt);

        register.setReceipt(saved);
        stateMachine.transition(register, TerminalState.SCANNING_ITEMS);
        cashRegisterRepository.save(register);
        log.info("Resumed postponed receipt #{} on {}", saved.getId(), register.getMode());
        return saved;
    }

    // =====================================================================
    // Service cash operations (cash-in / cash-out), returns & admin encashment
    // =====================================================================

    @Override
    public CashOperation cashIn(BigDecimal amount, String comment, Employee employee) {
        Shift shift = requireActiveShift();
        if (employee == null || !userAccess.hasRole(employee, EmployeeRole.CASHIER)) {
            throw new IllegalStateException("Службове внесення може виконувати лише касир або адміністратор");
        }
        BigDecimal validAmount = validatePositiveAmount(amount, "Сума службового внесення має бути більшою за нуль");

        CashierCashRegister cashier = getCashierRegister();
        cashier.setCurrentCashBalance(cashier.getCurrentCashBalance().add(validAmount).setScale(2, RoundingMode.HALF_UP));
        cashierRegisterRepository.save(cashier);

        CashOperation op = new CashOperation();
        op.setOperationType(CashOperationType.CASH_IN);
        op.setAmount(validAmount);
        op.setComment(comment != null && !comment.isBlank() ? comment.trim() : "Службове внесення готівки");
        op.setCreatedAt(LocalDateTime.now());
        op.setEmployee(employee);
        op.setShift(shift);
        op.setCashRegister(cashier);
        return saveCashOperation(op);
    }

    @Override
    public CashOperation cashOut(BigDecimal amount, String comment, Employee employee) {
        Shift shift = requireActiveShift();
        if (employee == null || !userAccess.hasRole(employee, EmployeeRole.CASHIER)) {
            throw new IllegalStateException("Службове вилучення може виконувати лише касир або адміністратор");
        }
        BigDecimal validAmount = validatePositiveAmount(amount, "Сума службового вилучення має бути більшою за нуль");

        CashierCashRegister cashier = getCashierRegister();
        if (cashier.getCurrentCashBalance().compareTo(validAmount) < 0) {
            throw new IllegalStateException("Недостатньо готівки в касі для вилучення (доступно: "
                    + cashier.getCurrentCashBalance() + " грн)");
        }
        cashier.setCurrentCashBalance(cashier.getCurrentCashBalance().subtract(validAmount).setScale(2, RoundingMode.HALF_UP));
        cashierRegisterRepository.save(cashier);

        CashOperation op = new CashOperation();
        op.setOperationType(CashOperationType.CASH_OUT);
        op.setAmount(validAmount);
        op.setComment(comment != null && !comment.isBlank() ? comment.trim() : "Службове вилучення готівки");
        op.setCreatedAt(LocalDateTime.now());
        op.setEmployee(employee);
        op.setShift(shift);
        op.setCashRegister(cashier);
        return saveCashOperation(op);
    }

    @Override
    public Receipt processReturn(Long receiptId, Map<Long, Float> itemsToReturn, String reason, Employee employee) {
        requireActiveShift();
        if (employee == null || !userAccess.hasRole(employee, EmployeeRole.CASHIER)) {
            throw new IllegalStateException("Оформити повернення може лише касир або адміністратор");
        }
        Receipt original = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new NoSuchElementException("Чек #" + receiptId + " не знайдено"));
        if (!isCompletedStatus(original.getReceiptStatus())) {
            throw new IllegalStateException("Повернення можливе лише для оплаченого чека (PAID / UNFISCALIZED_SUCCESS)");
        }

        // Map purchased items by productId
        Map<Long, ReceiptItem> purchasedMap = new HashMap<>();
        for (ReceiptItem item : original.getProductList()) {
            Product p = (Product) Hibernate.unproxy(item.getProductEntity());
            purchasedMap.put(p.getId(), item);
        }

        boolean fullReturn = itemsToReturn == null || itemsToReturn.isEmpty();
        if (!fullReturn) {
            fullReturn = itemsToReturn.size() == purchasedMap.size()
                    && itemsToReturn.entrySet().stream().allMatch(e -> {
                        ReceiptItem item = purchasedMap.get(e.getKey());
                        return item != null && e.getValue() != null
                                && Math.abs(item.getQuantity() - e.getValue()) < 0.0001f;
                    });
        }

        // Check previously returned quantities across partial returns for this receipt
        String partialMarker = "RET-OF-" + original.getId();
        Map<Long, Float> alreadyReturned = new HashMap<>();
        List<Receipt> previousReturns = receiptRepository.findByReceiptStatusInOrderByCreatingTimeDesc(
                EnumSet.of(ReceiptStatus.RETURNED, ReceiptStatus.VOIDED));
        if (previousReturns != null) {
            for (Receipt existingRet : previousReturns) {
                if (partialMarker.equals(existingRet.getFiscalNumber())) {
                    for (ReceiptItem ri : existingRet.getProductList()) {
                        Product p = (Product) Hibernate.unproxy(ri.getProductEntity());
                        alreadyReturned.merge(p.getId(), ri.getQuantity(), Float::sum);
                    }
                }
            }
        }
        if (fullReturn && !alreadyReturned.isEmpty()) {
            throw new IllegalStateException("За чеком #" + receiptId + " вже було оформлено часткове повернення");
        }

        if (fullReturn) {
            for (ReceiptItem item : original.getProductList()) {
                Product p = (Product) Hibernate.unproxy(item.getProductEntity());
                if (p instanceof FoodServiceProduct || p.getCategory() == ProductCategory.FAST_FOOD) {
                    throw new IllegalStateException(
                            "Товар фудсервісу «" + p.getName() + "» не підлягає поверненню. Оберіть конкретні позиції для часткового повернення.");
                }
            }
            BigDecimal refund = original.getTotalPrice();
            for (ReceiptItem item : original.getProductList()) {
                inventoryDeduction.restoreSoldItem(item.getProduct(), item.getQuantity());
            }
            adjustRegisterBalance(original, false);
            original.changeStatus(ReceiptStatus.RETURNED, employee);
            Receipt saved = receiptRepository.save(original);
            this.lastPrintedFile = receiptPrinter.printReceipt(saved);
            log.info("Full return completed for receipt #{} -> status=RETURNED (refund={})", saved.getId(), refund);
            return saved;
        }

        // Partial return
        BigDecimal grossOriginal = original.getProductList().stream()
                .map(ReceiptItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discountRatio = grossOriginal.compareTo(BigDecimal.ZERO) > 0
                ? original.getTotalPrice().divide(grossOriginal, 6, RoundingMode.HALF_UP)
                : BigDecimal.ONE;

        Receipt returnReceipt = new Receipt();
        returnReceipt.setCreatingTime(LocalDateTime.now());
        returnReceipt.setReceiptStatus(ReceiptStatus.RETURNED);
        returnReceipt.setPaymentType(original.getPaymentType() != null ? original.getPaymentType() : PaymentType.CASH);
        returnReceipt.setCashRegister(original.getCashRegister() != null ? original.getCashRegister() : getCashierRegister());
        returnReceipt.setEmployee(employee);
        returnReceipt.setClient(original.getClient());
        returnReceipt.setFiscalNumber(partialMarker);

        BigDecimal refundSum = BigDecimal.ZERO;
        for (Map.Entry<Long, Float> entry : itemsToReturn.entrySet()) {
            Long productId = entry.getKey();
            Float qty = entry.getValue();
            ReceiptItem purchased = purchasedMap.get(productId);
            if (purchased == null) {
                throw new IllegalArgumentException("Товар #" + productId + " відсутній у чеку #" + receiptId);
            }
            Product purchasedProduct = (Product) Hibernate.unproxy(purchased.getProductEntity());
            if (purchasedProduct instanceof FoodServiceProduct || purchasedProduct.getCategory() == ProductCategory.FAST_FOOD) {
                throw new IllegalStateException("Товар фудсервісу «" + purchasedProduct.getName() + "» не підлягає поверненню");
            }
            if (qty == null || qty <= 0) {
                throw new IllegalArgumentException("Кількість для повернення має бути додатною");
            }
            float prevReturned = alreadyReturned.getOrDefault(productId, 0f);
            if (prevReturned + qty > purchased.getQuantity() + 0.0001f) {
                throw new IllegalStateException("Кількість повернення перевищує куплену кількість для товару #" + productId);
            }

            Product p = (Product) Hibernate.unproxy(purchased.getProductEntity());
            ReceiptItem retItem = new ReceiptItem((Sellable) p, qty);
            retItem.setUnitPrice(purchased.getUnitPrice());
            retItem.recalculateSubtotal();
            retItem.setReceipt(returnReceipt);
            returnReceipt.getProductList().add(retItem);

            BigDecimal lineRefund = retItem.getSubtotal().multiply(discountRatio).setScale(2, RoundingMode.HALF_UP);
            refundSum = refundSum.add(lineRefund);
        }

        refundSum = refundSum.setScale(2, RoundingMode.HALF_UP);

        for (ReceiptItem ri : returnReceipt.getProductList()) {
            inventoryDeduction.restoreSoldItem(ri.getProduct(), ri.getQuantity());
        }
        returnReceipt.setTotalPrice(refundSum);
        returnReceipt.setPaidAmount(refundSum);
        adjustRegisterBalance(returnReceipt, false);

        Receipt savedReturn = receiptRepository.save(returnReceipt);
        this.lastPrintedFile = receiptPrinter.printReceipt(savedReturn);
        log.info("Partial return completed for receipt #{} -> return receipt #{} (refund={})",
                receiptId, savedReturn.getId(), refundSum);
        return savedReturn;
    }

    @Override
    public CashOperation performEncashment(List<CashDenomination> denominations, String comment, Employee admin) {
        return performEncashment(denominations, null, comment, admin);
    }

    @Override
    public CashOperation performEncashment(List<CashDenomination> denominations, BigDecimal manualAmount,
                                           String comment, Employee admin) {
        if (admin == null || admin.getRole() != EmployeeRole.ADMIN) {
            throw new IllegalStateException("Проводити та фіксувати інкасацію може лише адміністратор");
        }
        CashierCashRegister cashier = getCashierRegister();
        Shift activeShift = findActiveShift();
        BigDecimal expected = cashier.getCurrentCashBalance() != null
                ? cashier.getCurrentCashBalance().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal actualAmount;
        BigDecimal discrepancy;

        if (manualAmount != null) {
            actualAmount = validatePositiveAmount(manualAmount, "Сума інкасації має бути більшою за 0");
            if (actualAmount.compareTo(expected) > 0) {
                throw new IllegalStateException("Сума інкасації (" + actualAmount
                        + " грн) перевищує залишок готівки в касі (" + expected + " грн)");
            }
            cashier.setCurrentCashBalance(expected.subtract(actualAmount).setScale(2, RoundingMode.HALF_UP));
            discrepancy = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            CashReconciliation rec = reconcileCashDetailed(denominations);
            actualAmount = rec.actualCash();
            discrepancy = rec.difference();
            cashier.setCurrentCashBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        cashierRegisterRepository.save(cashier);

        CashOperation op = new CashOperation();
        op.setOperationType(CashOperationType.ENCASHMENT);
        op.setAmount(actualAmount);
        op.setExpectedAmount(expected);
        op.setDiscrepancy(discrepancy);
        op.setComment(comment != null && !comment.isBlank() ? comment.trim() : "Інкасація готівки адміністратором");
        op.setCreatedAt(LocalDateTime.now());
        op.setEmployee(admin);
        op.setShift(activeShift);
        op.setCashRegister(cashier);
        CashOperation saved = saveCashOperation(op);
        log.info("Admin {} recorded encashment: expected={}, actual={}, discrepancy={}",
                admin.getName(), expected, actualAmount, discrepancy);
        return saved;
    }

    @Override
    public List<CashOperation> findAllCashOperations() {
        return cashOperationRepository == null ? List.of() : cashOperationRepository.findAllByOrderByCreatedAtDesc();
    }

    @Override
    public List<CashOperation> findEncashments() {
        return cashOperationRepository == null
                ? List.of()
                : cashOperationRepository.findByOperationTypeOrderByCreatedAtDesc(CashOperationType.ENCASHMENT);
    }

    // =====================================================================
    // Pre-Z-Report Problematic Receipts Check & Resolution
    // =====================================================================

    @Override
    public List<Receipt> findProblematicReceipts() {
        List<Receipt> list = receiptRepository.findByReceiptStatusInOrderByCreatingTimeDesc(PROBLEMATIC_STATUSES);
        return list == null ? List.of() : list;
    }

    @Override
    public Receipt fiscalizeProblematicReceipt(Long receiptId, Employee actor) {
        if (actor == null || !userAccess.hasRole(actor, EmployeeRole.CASHIER)) {
            throw new IllegalStateException("Дофіскалізувати чек може лише касир або адміністратор");
        }
        Receipt receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new NoSuchElementException("Чек #" + receiptId + " не знайдено"));

        if (receipt.getReceiptStatus() == ReceiptStatus.UNFISCALIZED_SUCCESS) {
            PaymentType pt = receipt.getPaymentType() != null ? receipt.getPaymentType() : PaymentType.CARD;
            IFiscalGateway.FiscalResult fiscalResult = fiscalGateway.fiscalizeReceipt(
                    receipt.getId(), receipt.getTotalPrice(), pt.name());
            if (!fiscalResult.success()) {
                throw new IllegalStateException("ПРРО недоступний: неможливо дофіскалізувати чек #" + receiptId);
            }
            receipt.setFiscalNumber(fiscalResult.fiscalNumber());
            receipt.changeStatus(ReceiptStatus.PAID, actor);
            Receipt saved = receiptRepository.save(receipt);
            this.lastPrintedFile = receiptPrinter.printReceipt(saved);
            return saved;
        }

        if (receipt.getReceiptStatus() == ReceiptStatus.DRAFT || receipt.getReceiptStatus() == ReceiptStatus.POSTPONED) {
            if (receipt.getProductList().isEmpty()) {
                throw new IllegalStateException("Порожній відкритий чек #" + receiptId + " не можна пробити — анулюйте його (VOIDED)");
            }
            for (ReceiptItem item : receipt.getProductList()) {
                Product product = (Product) Hibernate.unproxy(item.getProductEntity());
                if (!inventoryDeduction.checkIngredientsAvailability(product, item.getQuantity())) {
                    throw new IllegalStateException("Недостатньо залишків для проведення чека: " + product.getName());
                }
            }
            PaymentType pt = receipt.getPaymentType() != null ? receipt.getPaymentType() : PaymentType.CARD;
            IFiscalGateway.FiscalResult fiscalResult = fiscalGateway.fiscalizeReceipt(
                    receipt.getId(), receipt.getTotalPrice(), pt.name());
            if (!fiscalResult.success()) {
                throw new IllegalStateException("ПРРО недоступний: неможливо пробити чек #" + receiptId);
            }
            for (ReceiptItem item : receipt.getProductList()) {
                inventoryDeduction.deductSoldItem(item.getProduct(), item.getQuantity());
            }
            receipt.setPaymentType(pt);
            receipt.setPaidAmount(receipt.getTotalPrice());
            receipt.setChangeAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            receipt.setFiscalNumber(fiscalResult.fiscalNumber());
            detachReceiptFromRegisters(receipt);
            adjustRegisterBalance(receipt, true);
            receipt.changeStatus(ReceiptStatus.PAID, actor);
            Receipt saved = receiptRepository.save(receipt);
            this.lastPrintedFile = receiptPrinter.printReceipt(saved);
            return saved;
        }

        throw new IllegalStateException("Чек #" + receiptId + " зі статусом " + receipt.getReceiptStatus() + " не потребує дофіскалізації");
    }

    @Override
    public Receipt voidProblematicReceipt(Long receiptId, Employee actor) {
        if (actor == null || !userAccess.hasRole(actor, EmployeeRole.CASHIER)) {
            throw new IllegalStateException("Анулювати проблемний чек може лише касир або адміністратор");
        }
        Receipt receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new NoSuchElementException("Чек #" + receiptId + " не знайдено"));
        ReceiptStatus prev = receipt.getReceiptStatus();
        if (prev == ReceiptStatus.VOIDED || prev == ReceiptStatus.CANCELLED) {
            return receipt;
        }

        if (isCompletedStatus(prev)) {
            for (ReceiptItem item : receipt.getProductList()) {
                inventoryDeduction.restoreSoldItem(item.getProduct(), item.getQuantity());
            }
            adjustRegisterBalance(receipt, false);
        } else {
            detachReceiptFromRegisters(receipt);
        }

        receipt.changeStatus(ReceiptStatus.VOIDED, actor);
        return receiptRepository.save(receipt);
    }

    @Override
    public Receipt overrideReceiptStatus(Long receiptId, ReceiptStatus newStatus, Employee employee) {
        if (employee == null || employee.getRole() != EmployeeRole.ADMIN) {
            throw new IllegalStateException("Змінювати статус чека може лише адміністратор");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("Вкажіть новий статус чека");
        }
        Receipt receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new NoSuchElementException("Чек #" + receiptId + " не знайдено"));
        ReceiptStatus previous = receipt.getReceiptStatus();
        if (previous == newStatus) {
            return receipt;
        }

        boolean wasActiveSale = isCompletedStatus(previous);
        boolean willBeActiveSale = isCompletedStatus(newStatus);

        if (!wasActiveSale && willBeActiveSale) {
            for (ReceiptItem item : receipt.getProductList()) {
                Product product = (Product) Hibernate.unproxy(item.getProductEntity());
                if (!inventoryDeduction.checkIngredientsAvailability(product, item.getQuantity())) {
                    throw new IllegalStateException("Недостатньо залишків для проведення чека: " + product.getName());
                }
            }
            for (ReceiptItem item : receipt.getProductList()) {
                inventoryDeduction.deductSoldItem(item.getProduct(), item.getQuantity());
            }
            detachReceiptFromRegisters(receipt);
            adjustRegisterBalance(receipt, true);
            if (newStatus == ReceiptStatus.PAID) {
                IFiscalGateway.FiscalResult fiscalResult = fiscalGateway.fiscalizeReceipt(
                        receipt.getId(), receipt.getTotalPrice(),
                        receipt.getPaymentType() != null ? receipt.getPaymentType().name() : PaymentType.CASH.name());
                if (fiscalResult.success()) {
                    receipt.setFiscalNumber(fiscalResult.fiscalNumber());
                } else {
                    newStatus = ReceiptStatus.UNFISCALIZED_SUCCESS;
                    receipt.setFiscalNumber("OFFLINE-UNFISCALIZED");
                }
            }
        } else if (wasActiveSale && !willBeActiveSale) {
            for (ReceiptItem item : receipt.getProductList()) {
                inventoryDeduction.restoreSoldItem(item.getProduct(), item.getQuantity());
            }
            adjustRegisterBalance(receipt, false);
        } else if (previous == ReceiptStatus.UNFISCALIZED_SUCCESS && newStatus == ReceiptStatus.PAID) {
            IFiscalGateway.FiscalResult fiscalResult = fiscalGateway.fiscalizeReceipt(
                    receipt.getId(), receipt.getTotalPrice(),
                    receipt.getPaymentType() != null ? receipt.getPaymentType().name() : PaymentType.CARD.name());
            if (!fiscalResult.success()) {
                throw new IllegalStateException("ПРРО недоступний: неможливо перевести чек у PAID");
            }
            receipt.setFiscalNumber(fiscalResult.fiscalNumber());
        } else {
            detachReceiptFromRegisters(receipt);
        }

        receipt.changeStatus(newStatus, employee);
        Receipt saved = receiptRepository.save(receipt);
        this.lastPrintedFile = receiptPrinter.printReceipt(saved);
        return saved;
    }

    @Override
    public List<Receipt> checkReceipts() {
        return receiptRepository.findAllByOrderByCreatingTimeDesc();
    }

    @Override
    public XReport generateXReport(RegisterMode mode) {
        Shift shift = requireActiveShift();
        CashRegister register = getRegister(resolveMode(mode));

        XReport report = new XReport();
        populateReportTotals(report, shift, register);
        XReport saved = xReportRepository.save(report);
        this.lastPrintedFile = receiptPrinter.printFiscalReport(saved);
        return saved;
    }

    @Override
    public ZReport generateZReport(RegisterMode mode) {
        ensureNoProblematicReceipts();

        // Automatically forcibly close all open shifts before closing the trading day
        List<Shift> openShifts = shiftRepository.findByEndDateTimeIsNull();
        Shift referenceShift = null;
        if (openShifts != null && !openShifts.isEmpty()) {
            referenceShift = openShifts.get(openShifts.size() - 1);
            for (Shift open : openShifts) {
                if (open.getEndDateTime() == null) {
                    open.setEndDateTime(LocalDateTime.now());
                    shiftRepository.save(open);
                }
            }
        } else {
            List<Shift> allShifts = shiftRepository.findAllByOrderByStartDateTimeDesc();
            if (allShifts != null && !allShifts.isEmpty()) {
                referenceShift = allShifts.get(0);
            }
        }

        ZReport report = generateZReportForShift(referenceShift);

        CashierCashRegister cashierRegister = getCashierRegister();
        SelfServiceCashRegister selfServiceRegister = getSelfServiceRegister();
        stateMachine.transition(cashierRegister, TerminalState.LOCKED_SHIFT_CLOSED);
        stateMachine.transition(selfServiceRegister, TerminalState.LOCKED_SHIFT_CLOSED);
        selfServiceRegister.setAgeApproved(false);
        selfServiceRegister.setPendingRestrictedBarcode(null);
        cashierRegisterRepository.save(cashierRegister);
        selfServiceRegisterRepository.save(selfServiceRegister);

        log.info("Generated Z-Report #{} and locked registers for end of trading day", report.getId());
        return report;
    }

    @Override
    public BigDecimal reconcileCash(List<CashDenomination> denominations) {
        return reconcileCashDetailed(denominations).difference();
    }

    @Override
    public CashReconciliation reconcileCashDetailed(List<CashDenomination> denominations) {
        BigDecimal actual = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (denominations != null) {
            for (CashDenomination denomination : denominations) {
                if (denomination.getCount() < 0) {
                    throw new IllegalArgumentException("Кількість купюр не може бути від'ємною");
                }
                actual = actual.add(denomination.getTotal());
            }
        }
        CashierCashRegister cashier = getCashierRegister();
        BigDecimal expected = cashier.getCurrentCashBalance() != null
                ? cashier.getCurrentCashBalance().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal difference = actual.subtract(expected).setScale(2, RoundingMode.HALF_UP);
        return new CashReconciliation(expected, actual, difference, difference.compareTo(BigDecimal.ZERO) == 0);
    }

    @Override
    public Shift findActiveShift() {
        return shiftRepository.findFirstByEndDateTimeIsNullOrderByStartDateTimeDesc().orElse(null);
    }

    @Override
    public List<Shift> findAllShifts() {
        return shiftRepository.findAllByOrderByStartDateTimeDesc();
    }

    @Override
    public List<FiscalReport> findAllFiscalReports() {
        return fiscalReportRepository.findAllByOrderByPrintDateTimeDesc();
    }

    @Override
    public CashRegister getRegister(RegisterMode mode) {
        return mode == RegisterMode.SELF_SERVICE_MODE ? getSelfServiceRegister() : getCashierRegister();
    }

    @Override
    public CashierCashRegister getCashierRegister() {
        return cashierRegisterRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Каса касира (CashierCashRegister) не ініціалізована"));
    }

    @Override
    public SelfServiceCashRegister getSelfServiceRegister() {
        return selfServiceRegisterRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Каса самообслуговування (SelfServiceCashRegister) не ініціалізована"));
    }

    @Override
    public String getLastPrintedFile() {
        return lastPrintedFile;
    }

    // =====================================================================
    // Internal helpers
    // =====================================================================

    private void ensureNoProblematicReceipts() {
        List<Receipt> problematic = findProblematicReceipts();
        if (!problematic.isEmpty()) {
            throw new ProblematicReceiptsException(
                    "Неможливо закрити зміну та сформувати Z-звіт: виявлено непробиті або незавершені чеки ("
                            + problematic.size() + " шт.). Пробийте (дофіскалізуйте) або анулюйте (VOIDED) кожен чек.",
                    problematic
            );
        }
    }

    private void finishCustomerServiceOnRegister(CashRegister register) {
        stateMachine.transition(register, TerminalState.COMPLETING_SERVICE);
        register.setReceipt(null);
        if (register instanceof SelfServiceCashRegister selfService) {
            selfService.setAgeApproved(false);
            selfService.setPendingRestrictedBarcode(null);
            stateMachine.transition(register, TerminalState.WAITING_FOR_CLIENT);
        } else {
            stateMachine.transition(register, TerminalState.CASHIER_MODE);
        }
        cashRegisterRepository.save(register);
    }

    private void detachReceiptFromRegisters(Receipt receipt) {
        if (receipt == null || receipt.getId() == null) {
            return;
        }
        for (CashRegister register : List.of(getCashierRegister(), getSelfServiceRegister())) {
            if (register.getReceipt() != null && Objects.equals(register.getReceipt().getId(), receipt.getId())) {
                register.setReceipt(null);
                if (register.getTerminalState() != TerminalState.LOCKED_SHIFT_CLOSED) {
                    if (register instanceof SelfServiceCashRegister selfService) {
                        selfService.setAgeApproved(false);
                        selfService.setPendingRestrictedBarcode(null);
                        register.setTerminalState(TerminalState.WAITING_FOR_CLIENT);
                    } else {
                        register.setTerminalState(TerminalState.CASHIER_MODE);
                    }
                }
                cashRegisterRepository.save(register);
            }
        }
    }

    private void ensureCashForRefund(PaymentType paymentType, BigDecimal refund) {
        if (paymentType == null || paymentType == PaymentType.CASH) {
            CashierCashRegister cashier = getCashierRegister();
            if (cashier.getCurrentCashBalance().compareTo(refund) < 0) {
                throw new IllegalStateException("Недостатньо готівки в касі для повернення "
                        + refund + " грн (доступно: " + cashier.getCurrentCashBalance() + " грн)");
            }
        }
    }

    private CashOperation saveCashOperation(CashOperation op) {
        return cashOperationRepository != null ? cashOperationRepository.save(op) : op;
    }

    private static BigDecimal validatePositiveAmount(BigDecimal amount, String message) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(message);
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private ZReport generateZReportForShift(Shift shift) {
        CashierCashRegister cashierRegister = getCashierRegister();
        SelfServiceCashRegister selfServiceRegister = getSelfServiceRegister();

        ZReport zReport = new ZReport();
        populateReportTotals(zReport, shift, cashierRegister);
        ZReport saved = zReportRepository.save(zReport);

        fiscalGateway.sendFiscalReport("Z", saved.getId(), saved.getTotalSales(),
                saved.getCashTotal(), saved.getCardTotal(), saved.getReturnsTotal(), saved.getTaxTotal());
        this.lastPrintedFile = receiptPrinter.printFiscalReport(saved);

        zReport.setCashRegister(selfServiceRegister);
        zReport.zeroOutRegister();
        selfServiceRegisterRepository.save(selfServiceRegister);

        zReport.setCashRegister(cashierRegister);
        zReport.zeroOutRegister();
        cashierRegisterRepository.save(cashierRegister);
        return saved;
    }

    private void populateReportTotals(FiscalReport report, Shift shift, CashRegister primaryRegister) {
        LocalDateTime start;
        LocalDateTime end = LocalDateTime.now();
        if (report instanceof ZReport) {
            start = LocalDateTime.now().toLocalDate().atStartOfDay();
            List<FiscalReport> allReports = fiscalReportRepository != null
                    ? fiscalReportRepository.findAllByOrderByPrintDateTimeDesc()
                    : List.of();
            if (allReports != null) {
                for (FiscalReport fr : allReports) {
                    if (Hibernate.unproxy(fr) instanceof ZReport && fr.getPrintDateTime() != null) {
                        start = fr.getPrintDateTime();
                        break;
                    }
                }
            }
            if (shift != null && shift.getStartDateTime() != null && shift.getStartDateTime().isBefore(start)
                    && (allReports == null || allReports.isEmpty())) {
                start = shift.getStartDateTime();
            }
        } else {
            start = shift != null && shift.getStartDateTime() != null
                    ? shift.getStartDateTime()
                    : LocalDateTime.now().toLocalDate().atStartOfDay();
            if (shift != null && shift.getEndDateTime() != null) {
                end = shift.getEndDateTime();
            }
        }
        List<Receipt> shiftReceipts = receiptRepository.findByCreatingTimeBetweenOrderByCreatingTimeDesc(start, end);

        BigDecimal cashTotal = BigDecimal.ZERO;
        BigDecimal cardTotal = BigDecimal.ZERO;
        BigDecimal returnsTotal = BigDecimal.ZERO;

        for (Receipt r : shiftReceipts) {
            if (isCompletedStatus(r.getReceiptStatus())) {
                if (r.getPaymentType() == PaymentType.CARD) {
                    cardTotal = cardTotal.add(r.getTotalPrice());
                } else {
                    cashTotal = cashTotal.add(r.getTotalPrice());
                }
            } else if (r.getReceiptStatus() == ReceiptStatus.RETURNED
                    || r.getReceiptStatus() == ReceiptStatus.VOIDED) {
                returnsTotal = returnsTotal.add(r.getTotalPrice());
            }
        }

        report.setPrintDateTime(LocalDateTime.now());
        report.setShift(shift);
        report.setCashRegister(primaryRegister);
        report.setCashTotal(cashTotal.setScale(2, RoundingMode.HALF_UP));
        report.setCardTotal(cardTotal.setScale(2, RoundingMode.HALF_UP));
        report.setReturnsTotal(returnsTotal.setScale(2, RoundingMode.HALF_UP));
        report.calculateTotals();
        report.setTaxTotal(report.getTotalSales().divide(VAT_DIVISOR, 2, RoundingMode.HALF_UP));
    }

    private void adjustRegisterBalance(Receipt receipt, boolean add) {
        CashRegister register = receipt.getCashRegister() != null
                ? (CashRegister) Hibernate.unproxy(receipt.getCashRegister())
                : getCashierRegister();
        BigDecimal delta = receipt.getTotalPrice() != null ? receipt.getTotalPrice() : BigDecimal.ZERO;
        if (!add) {
            delta = delta.negate();
        }
        register.setDayRevenue(register.getDayRevenue().add(delta).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
        if (receipt.getPaymentType() == PaymentType.CARD) {
            register.setCurrentCardBalance(register.getCurrentCardBalance().add(delta).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
        } else {
            register.setCurrentCashBalance(register.getCurrentCashBalance().add(delta).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
        }
        cashRegisterRepository.save(register);
    }

    private Shift requireActiveShift() {
        return shiftRepository.findFirstByEndDateTimeIsNullOrderByStartDateTimeDesc()
                .orElseThrow(() -> new IllegalStateException("Каса заблокована: спершу відкрийте робочу зміну"));
    }

    private Receipt requireDraftReceipt(CashRegister register) {
        Receipt receipt = register.getReceipt();
        if (receipt == null || receipt.getReceiptStatus() != ReceiptStatus.DRAFT) {
            throw new IllegalStateException("Немає активного відкритого чека на терміналі");
        }
        return receipt;
    }

    private RegisterMode resolveMode(RegisterMode mode) {
        return mode != null ? mode : activeMode;
    }

    private static boolean isCompletedStatus(ReceiptStatus status) {
        return status == ReceiptStatus.PAID || status == ReceiptStatus.UNFISCALIZED_SUCCESS;
    }
}
