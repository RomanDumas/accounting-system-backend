package com.accountingsystem.warehouse.domain;


/**
 * Logistics status for StockTransfer and SupplyOrder.
 */
public enum TransferStatus {
    IN_TRANSIT,
    VERIFIED,
    DISCREPANCY_FOUND
}
