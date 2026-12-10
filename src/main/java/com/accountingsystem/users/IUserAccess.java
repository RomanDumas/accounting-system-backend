package com.accountingsystem.users;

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
