package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.ZReport;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ZReportRepository extends JpaRepository<ZReport, Long> {
}
