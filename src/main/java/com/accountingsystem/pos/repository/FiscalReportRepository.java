package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.FiscalReport;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FiscalReportRepository extends JpaRepository<FiscalReport, Long> {
    List<FiscalReport> findAllByOrderByPrintDateTimeDesc();
}
