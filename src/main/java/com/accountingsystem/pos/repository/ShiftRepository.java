package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.Shift;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ShiftRepository extends JpaRepository<Shift, Long> {
    List<Shift> findByEndDateTimeIsNull();

    Optional<Shift> findFirstByEndDateTimeIsNullOrderByStartDateTimeDesc();

    List<Shift> findAllByOrderByStartDateTimeDesc();
}
