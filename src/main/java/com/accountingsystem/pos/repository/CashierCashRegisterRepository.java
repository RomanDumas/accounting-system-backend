package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.CashierCashRegister;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CashierCashRegisterRepository extends JpaRepository<CashierCashRegister, Long> {
}
