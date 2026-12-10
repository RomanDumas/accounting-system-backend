package com.accountingsystem.users;

import com.accountingsystem.users.domain.Client;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Provided interface of UserAndLoyaltyModule for loyalty lookup and registration.
 */
public interface ILoyaltyService {
    Optional<Client> findClientByLoyalty(String phoneOrBarcode);

    Client registerClient(String name, String phone);

    void accruePoints(Client client, BigDecimal purchaseTotal);

    List<Client> findAllClients();
}
