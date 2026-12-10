package com.accountingsystem.pos.domain;


/**
 * Receipt statuses defined in Class Diagram, domain specification, and postponed receipt workflow.
 */
public enum ReceiptStatus {
    DRAFT,
    POSTPONED,
    PAID,
    UNFISCALIZED_SUCCESS,
    RETURNED,
    CANCELLED,
    VOIDED
}
