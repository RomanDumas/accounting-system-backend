package com.accountingsystem.warehouse;

/**
 * Lifecycle status for StockDocument subclasses.
 */
public enum DocumentStatus {
    DRAFT,
    PENDING_APPROVAL,
    REJECTED,
    APPROVED,
    COMPLETED,
    CANCELLED
}
