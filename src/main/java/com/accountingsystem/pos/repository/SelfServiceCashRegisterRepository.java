package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.SelfServiceCashRegister;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SelfServiceCashRegisterRepository extends JpaRepository<SelfServiceCashRegister, Long> {
}
