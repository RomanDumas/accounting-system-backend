package com.accountingsystem.core;

import com.accountingsystem.integration.network.CentralNetworkServer;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Provided interface of CoreOrchestrator for CentralNetworkServer (Component Diagram).
 */
public interface IPriceSyncReceiver {
    void syncPricesFromCentralServer(Map<String, BigDecimal> priceUpdates);
}
