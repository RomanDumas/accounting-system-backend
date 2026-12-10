package com.accountingsystem.users.controller;

import com.accountingsystem.core.service.AccountingSystem;
import com.accountingsystem.users.ILoyaltyService;
import com.accountingsystem.users.dto.UserDtos.ClientDto;
import com.accountingsystem.users.dto.UserDtos.RegisterClientRequest;
import com.accountingsystem.users.dto.UserMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/loyalty")
@RequiredArgsConstructor
public class LoyaltyController {

    private final ILoyaltyService loyaltyService;
    private final AccountingSystem accountingSystem;
    private final UserMapper mapper;

    @GetMapping("/clients")
    public List<ClientDto> listClients() {
        return loyaltyService.findAllClients().stream().map(mapper::toClientDto).toList();
    }

    @GetMapping("/clients/lookup")
    public ClientDto lookupClient(@RequestParam String query) {
        return mapper.toClientDto(accountingSystem.findClientByLoyalty(query));
    }

    @PostMapping("/clients")
    public ClientDto registerClient(@Valid @RequestBody RegisterClientRequest request) {
        return mapper.toClientDto(loyaltyService.registerClient(request.name(), request.phone()));
    }
}
