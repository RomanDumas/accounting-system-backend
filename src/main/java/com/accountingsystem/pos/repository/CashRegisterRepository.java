package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.CashRegister;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CashRegisterRepository extends JpaRepository<CashRegister, Long> {
}
