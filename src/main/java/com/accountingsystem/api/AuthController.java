package com.accountingsystem.api;

import com.accountingsystem.api.dto.ApiDtos.EmployeeDto;
import com.accountingsystem.api.dto.DtoMapper;
import com.accountingsystem.users.CurrentEmployeeProvider;
import com.accountingsystem.users.IUserAccess;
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
    private final DtoMapper mapper;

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
