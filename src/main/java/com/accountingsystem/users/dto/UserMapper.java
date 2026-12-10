package com.accountingsystem.users.dto;

import com.accountingsystem.users.domain.Client;
import com.accountingsystem.users.domain.Employee;
import com.accountingsystem.users.dto.UserDtos.ClientDto;
import com.accountingsystem.users.dto.UserDtos.EmployeeDto;
import org.springframework.stereotype.Component;

/**
 * Maps user and loyalty domain entities to REST DTO records.
 */
@Component
public class UserMapper {

    public EmployeeDto toEmployeeDto(Employee e) {
        return new EmployeeDto(e.getId(), e.getName(), e.getNumber(), e.getUsername(), e.getRole(), e.getBadgeBarcode());
    }

    public ClientDto toClientDto(Client c) {
        return new ClientDto(c.getId(), c.getName(), c.getNumber(), c.getPoints(), c.getLoyaltyCardBarcode());
    }
}
