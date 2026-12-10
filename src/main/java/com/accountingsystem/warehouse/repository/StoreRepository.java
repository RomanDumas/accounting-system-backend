package com.accountingsystem.warehouse.repository;

import com.accountingsystem.warehouse.domain.Store;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StoreRepository extends JpaRepository<Store, Integer> {
    List<Store> findAllByOrderByIdAsc();
}
