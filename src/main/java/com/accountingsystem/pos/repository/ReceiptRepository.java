package com.accountingsystem.pos.repository;

import com.accountingsystem.pos.domain.Receipt;
import com.accountingsystem.pos.domain.ReceiptStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {
    List<Receipt> findByCreatingTimeBetweenOrderByCreatingTimeDesc(LocalDateTime start, LocalDateTime end);

    List<Receipt> findAllByOrderByCreatingTimeDesc();

    List<Receipt> findByReceiptStatus(ReceiptStatus status);

    List<Receipt> findByReceiptStatusOrderByCreatingTimeDesc(ReceiptStatus status);

    List<Receipt> findByReceiptStatusInOrderByCreatingTimeDesc(Collection<ReceiptStatus> statuses);
}
