package com.accountingsystem.core.service;

import java.time.LocalDateTime;

/**
 * Period value object used by AccountingSystem.viewAnalytics(DateRange).
 */
public record DateRange(LocalDateTime start, LocalDateTime end) {
}
