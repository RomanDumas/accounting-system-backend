package com.accountingsystem.pos.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Full-service cashier register supporting cash/card payments and shift management.
 */
@Entity
@Table(name = "cashier_cash_registers")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class CashierCashRegister extends CashRegister {

    @OneToMany(mappedBy = "cashRegister", fetch = FetchType.LAZY)
    private List<Shift> shifts = new ArrayList<>();

    public void registerClient(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Phone number must not be blank");
        }
    }
}
