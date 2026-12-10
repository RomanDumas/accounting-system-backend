package com.accountingsystem.users;

import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.domain.EmployeeRole;

import java.util.List;
import java.util.Optional;

/**
 * Provided interface of UserAndLoyaltyModule for employee access and verification.
 */
public interface IUserAccess {
    Optional<Employee> findEmployeeById(Long id);

    Optional<Employee> findEmployeeByUsername(String username);

    Optional<Employee> findEmployeeByBadgeBarcode(String badgeBarcode);

    List<Employee> findAllEmployees();

    boolean hasRole(Employee employee, EmployeeRole requiredRole);
}
