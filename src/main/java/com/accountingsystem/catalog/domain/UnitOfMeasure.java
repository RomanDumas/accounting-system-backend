package com.accountingsystem.catalog.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Unit of measure for catalog products and warehouse stock items ("шт", "кг", "г", "л").
 */
public enum UnitOfMeasure {
    PCS("шт"),
    KG("кг"),
    G("г"),
    L("л");

    private final String label;

    UnitOfMeasure(String label) {
        this.label = label;
    }

    @JsonValue
    public String getLabel() {
        return label;
    }

    @JsonCreator
    public static UnitOfMeasure fromValue(String value) {
        if (value == null || value.isBlank()) {
            return PCS;
        }
        String trimmed = value.trim();
        for (UnitOfMeasure uom : values()) {
            if (uom.name().equalsIgnoreCase(trimmed) || uom.label.equalsIgnoreCase(trimmed)) {
                return uom;
            }
        }
        throw new IllegalArgumentException("Невідома одиниця виміру: " + value);
    }
}
