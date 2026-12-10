package com.accountingsystem.users.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Loyalty program participant entity.
 */
@Entity
@Table(name = "clients")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class Client extends User {

    @Column(name = "points", nullable = false)
    protected int points;

    @Column(name = "loyalty_card_barcode", nullable = false, unique = true)
    private String loyaltyCardBarcode;
}
