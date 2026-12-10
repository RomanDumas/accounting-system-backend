package com.accountingsystem.pricetag.repository;

import com.accountingsystem.pricetag.domain.PriceTag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PriceTagRepository extends JpaRepository<PriceTag, Long> {
    List<PriceTag> findAllByOrderByCreatingDateDescIdDesc();
}
