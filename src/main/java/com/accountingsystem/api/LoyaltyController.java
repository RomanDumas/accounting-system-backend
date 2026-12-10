package com.accountingsystem.api;

import com.accountingsystem.api.dto.ApiDtos.ClientDto;
import com.accountingsystem.api.dto.ApiDtos.RegisterClientRequest;
import com.accountingsystem.api.dto.DtoMapper;
import com.accountingsystem.core.AccountingSystem;
import com.accountingsystem.users.ILoyaltyService;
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
    private final DtoMapper mapper;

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
