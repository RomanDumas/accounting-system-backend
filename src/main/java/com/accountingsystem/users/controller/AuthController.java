package com.accountingsystem.users.controller;

import com.accountingsystem.users.IUserAccess;
import com.accountingsystem.users.dto.UserDtos.EmployeeDto;
import com.accountingsystem.users.dto.UserMapper;
import com.accountingsystem.users.service.CurrentEmployeeProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final CurrentEmployeeProvider currentEmployeeProvider;
    private final IUserAccess userAccess;
    private final UserMapper mapper;

    @GetMapping("/me")
    public EmployeeDto me() {
        return mapper.toEmployeeDto(currentEmployeeProvider.getCurrentEmployee());
    }

    @GetMapping("/employees")
    @PreAuthorize("hasRole('ADMIN')")
    public List<EmployeeDto> listEmployees() {
        return userAccess.findAllEmployees().stream().map(mapper::toEmployeeDto).toList();
    }
}
