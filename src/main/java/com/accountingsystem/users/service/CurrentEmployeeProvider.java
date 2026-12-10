package com.accountingsystem.users.service;

import com.accountingsystem.users.IUserAccess;
import com.accountingsystem.users.domain.Employee;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resolves the authenticated {@link Employee} operating the StoreTerminal.
 */
@Component
@RequiredArgsConstructor
public class CurrentEmployeeProvider {

    private final IUserAccess userAccess;

    public Employee getCurrentEmployee() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("Працівник не автентифікований");
        }
        return userAccess.findEmployeeByUsername(authentication.getName())
                .orElseThrow(() -> new IllegalStateException("Працівника " + authentication.getName() + " не знайдено"));
    }
}
