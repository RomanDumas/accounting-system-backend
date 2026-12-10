package com.accountingsystem.integration.network;

import com.accountingsystem.catalog.domain.Product;
import com.accountingsystem.catalog.domain.Sellable;
import com.accountingsystem.core.IPriceSyncReceiver;
import com.accountingsystem.core.service.AccountingSystem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter for CentralNetworkServer pushing centralized price updates to AccountingSystem.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CentralNetworkServer {

    private final IPriceSyncReceiver priceSyncReceiver;

    public void pushPriceUpdates(Map<String, BigDecimal> priceUpdates) {
        log.info("CentralNetworkServer pushing {} price update(s) via HTTPS/VPN",
                priceUpdates == null ? 0 : priceUpdates.size());
        priceSyncReceiver.syncPricesFromCentralServer(priceUpdates);
    }

    public Map<String, BigDecimal> buildSampleOvernightUpdates(List<Product> products) {
        Map<String, BigDecimal> updates = new LinkedHashMap<>();
        int count = 0;
        for (Product product : products) {
            if (product instanceof Sellable && count < 3) {
                BigDecimal adjusted = product.getSellingPrice()
                        .multiply(new BigDecimal("1.05"))
                        .setScale(2, RoundingMode.HALF_UP);
                updates.put(product.getBarcode(), adjusted);
                count++;
            }
        }
        return updates;
    }
}
