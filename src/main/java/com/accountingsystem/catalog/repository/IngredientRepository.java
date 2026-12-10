package com.accountingsystem.catalog.repository;

import com.accountingsystem.catalog.domain.Ingredient;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IngredientRepository extends JpaRepository<Ingredient, Long> {
}
