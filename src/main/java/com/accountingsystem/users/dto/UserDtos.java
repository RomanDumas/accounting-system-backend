package com.accountingsystem.users.dto;

import com.accountingsystem.users.domain.EmployeeRole;
import jakarta.validation.constraints.NotBlank;

/**
 * REST DTO records for UserAndLoyaltyModule.
 */
public final class UserDtos {

    private UserDtos() {
    }

    public record EmployeeDto(Long id, String name, String number, String username, EmployeeRole role, String badgeBarcode) {
    }

    public record ClientDto(Long id, String name, String number, int points, String loyaltyCardBarcode) {
    }

    public record RegisterClientRequest(String name, @NotBlank String phone) {
    }
}
