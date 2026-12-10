package com.accountingsystem.integration.hardware;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Peripheral emulator for BankPOSTerminal card acquiring over USB/RS-232.
 */
@Slf4j
@Component
public class BankPOSTerminal {

    private final AtomicBoolean simulateDecline = new AtomicBoolean(false);

    public boolean processTransaction(BigDecimal totalPrice) {
        if (totalPrice == null || totalPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сума банківської транзакції має бути додатною");
        }
        if (simulateDecline.get()) {
            log.warn("BankPOSTerminal declined card transaction of {} UAH (simulated)", totalPrice);
            return false;
        }
        log.info("BankPOSTerminal approved card transaction of {} UAH", totalPrice);
        return true;
    }

    public boolean isSimulateDecline() {
        return simulateDecline.get();
    }

    public void setSimulateDecline(boolean decline) {
        this.simulateDecline.set(decline);
    }
}
