package com.accountingsystem.pos;

import java.util.List;

/**
 * Thrown when attempting to close a shift / generate a ZReport while unfiscalized, draft,
 * or postponed receipts remain unresolved.
 */
public class ProblematicReceiptsException extends IllegalStateException {

    private final List<Receipt> problematicReceipts;

    public ProblematicReceiptsException(String message, List<Receipt> problematicReceipts) {
        super(message);
        this.problematicReceipts = List.copyOf(problematicReceipts);
    }

    public List<Receipt> getProblematicReceipts() {
        return problematicReceipts;
    }
}
