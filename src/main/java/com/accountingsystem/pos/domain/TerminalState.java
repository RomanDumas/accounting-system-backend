package com.accountingsystem.pos.domain;


/**
 * Terminal lifecycle states matching the UML State Machine Diagram.
 */
public enum TerminalState {
    LOCKED_SHIFT_CLOSED,
    WAITING_FOR_CLIENT,
    SCANNING_ITEMS,
    WAITING_18_PLUS_APPROVAL,
    PROCESSING_CARD_PAYMENT,
    COMPLETING_SERVICE,
    CASHIER_SERVICE_MENU,
    CASHIER_MODE
}
