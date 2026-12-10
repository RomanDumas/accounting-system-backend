package com.accountingsystem.pos.service;

import com.accountingsystem.pos.domain.CashRegister;
import com.accountingsystem.pos.domain.TerminalState;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Enforces the terminal lifecycle transitions defined in the UML State Machine Diagram.
 */
@Component
public class TerminalStateMachine {

    private final Map<TerminalState, Set<TerminalState>> transitions = new EnumMap<>(TerminalState.class);

    public TerminalStateMachine() {
        transitions.put(TerminalState.LOCKED_SHIFT_CLOSED, EnumSet.of(
                TerminalState.WAITING_FOR_CLIENT,
                TerminalState.CASHIER_MODE
        ));
        transitions.put(TerminalState.WAITING_FOR_CLIENT, EnumSet.of(
                TerminalState.SCANNING_ITEMS,
                TerminalState.CASHIER_SERVICE_MENU,
                TerminalState.CASHIER_MODE,
                TerminalState.LOCKED_SHIFT_CLOSED
        ));
        transitions.put(TerminalState.CASHIER_MODE, EnumSet.of(
                TerminalState.SCANNING_ITEMS,
                TerminalState.WAITING_FOR_CLIENT,
                TerminalState.CASHIER_SERVICE_MENU,
                TerminalState.LOCKED_SHIFT_CLOSED
        ));
        transitions.put(TerminalState.CASHIER_SERVICE_MENU, EnumSet.of(
                TerminalState.WAITING_FOR_CLIENT,
                TerminalState.SCANNING_ITEMS,
                TerminalState.CASHIER_MODE,
                TerminalState.CASHIER_SERVICE_MENU,
                TerminalState.LOCKED_SHIFT_CLOSED
        ));
        transitions.put(TerminalState.SCANNING_ITEMS, EnumSet.of(
                TerminalState.SCANNING_ITEMS,
                TerminalState.WAITING_18_PLUS_APPROVAL,
                TerminalState.PROCESSING_CARD_PAYMENT,
                TerminalState.COMPLETING_SERVICE,
                TerminalState.CASHIER_SERVICE_MENU,
                TerminalState.CASHIER_MODE,
                TerminalState.WAITING_FOR_CLIENT,
                TerminalState.LOCKED_SHIFT_CLOSED
        ));
        transitions.put(TerminalState.WAITING_18_PLUS_APPROVAL, EnumSet.of(
                TerminalState.SCANNING_ITEMS,
                TerminalState.CASHIER_SERVICE_MENU,
                TerminalState.COMPLETING_SERVICE,
                TerminalState.LOCKED_SHIFT_CLOSED
        ));
        transitions.put(TerminalState.PROCESSING_CARD_PAYMENT, EnumSet.of(
                TerminalState.COMPLETING_SERVICE,
                TerminalState.SCANNING_ITEMS,
                TerminalState.LOCKED_SHIFT_CLOSED
        ));
        transitions.put(TerminalState.COMPLETING_SERVICE, EnumSet.of(
                TerminalState.WAITING_FOR_CLIENT,
                TerminalState.CASHIER_MODE,
                TerminalState.LOCKED_SHIFT_CLOSED
        ));
    }

    public void transition(CashRegister register, TerminalState target) {
        if (register == null || target == null) {
            throw new IllegalArgumentException("Каса та цільовий стан мають бути задані");
        }
        TerminalState current = register.getTerminalState();
        if (current == target) {
            return;
        }
        Set<TerminalState> allowed = transitions.getOrDefault(current, EnumSet.noneOf(TerminalState.class));
        if (!allowed.contains(target)) {
            throw new IllegalStateException(
                    "Недозволений перехід стану термінала: " + current + " -> " + target);
        }
        register.setTerminalState(target);
    }
}
