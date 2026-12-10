package com.accountingsystem.core.dto;

import com.accountingsystem.pos.domain.CashDenomination;
import com.accountingsystem.pos.domain.CashOperationType;
import com.accountingsystem.pos.domain.ReceiptStatus;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * REST DTO records for CoreOrchestrator / administrative operations.
 */
public final class AdminDtos {

    private AdminDtos() {
    }

    public record CashOperationDto(
            Long id,
            CashOperationType operationType,
            BigDecimal amount,
            BigDecimal expectedAmount,
            BigDecimal discrepancy,
            BigDecimal currentCashBalance,
            String comment,
            LocalDateTime createdAt,
            String employeeName,
            Long shiftId
    ) {
    }

    public record EncashmentRequest(List<CashDenomination> denominations, BigDecimal manualAmount, String comment) {
    }

    public record EditShiftTimeRequest(@NotNull LocalDateTime startDateTime, LocalDateTime endDateTime) {
    }

    public record OverrideReceiptStatusRequest(@NotNull ReceiptStatus status) {
    }

    public record ToggleRequest(boolean enabled) {
    }
}
