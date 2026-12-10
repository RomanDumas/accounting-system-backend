package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.XReport;
import org.springframework.data.jpa.repository.JpaRepository;

public interface XReportRepository extends JpaRepository<XReport, Long> {
}
