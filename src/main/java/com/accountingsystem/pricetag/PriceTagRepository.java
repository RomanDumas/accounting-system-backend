package com.accountingsystem.pricetag;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PriceTagRepository extends JpaRepository<PriceTag, Long> {
    List<PriceTag> findAllByOrderByCreatingDateDescIdDesc();
}
