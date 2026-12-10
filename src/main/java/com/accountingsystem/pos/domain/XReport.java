package com.accountingsystem.pos.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Interim fiscal X-Report without zeroing cash register counters.
 */
@Entity
@Table(name = "x_reports")
@PrimaryKeyJoinColumn(name = "id")
@Getter
@Setter
@NoArgsConstructor
public class XReport extends FiscalReport {
}
