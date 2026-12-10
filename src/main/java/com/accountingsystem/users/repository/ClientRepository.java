package com.accountingsystem.users.repository;

import com.accountingsystem.users.domain.Client;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ClientRepository extends JpaRepository<Client, Long> {
    Optional<Client> findByLoyaltyCardBarcode(String loyaltyCardBarcode);

    Optional<Client> findByNumber(String number);

    @Query("SELECT c FROM Client c WHERE c.number = :value OR c.loyaltyCardBarcode = :value")
    Optional<Client> findByNumberOrLoyaltyCardBarcode(@Param("value") String value);
}
