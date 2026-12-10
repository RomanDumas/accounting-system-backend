package com.accountingsystem.users.repository;

import com.accountingsystem.users.domain.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    Optional<Employee> findByUsername(String username);

    Optional<Employee> findByBadgeBarcode(String badgeBarcode);
}
