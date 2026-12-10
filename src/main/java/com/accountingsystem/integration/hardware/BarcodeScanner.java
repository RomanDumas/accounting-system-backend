package com.accountingsystem.integration.hardware;

import org.springframework.stereotype.Component;

/**
 * Peripheral emulator for USB/RS-232 BarcodeScanner.
 */
@Component
public class BarcodeScanner {

    public String scan(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            throw new IllegalArgumentException("Штрихкод не може бути порожнім");
        }
        return rawInput.trim();
    }
}
