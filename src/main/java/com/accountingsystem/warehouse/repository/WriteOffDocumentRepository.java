package com.accountingsystem.warehouse.repository;

import com.accountingsystem.warehouse.domain.WriteOffDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WriteOffDocumentRepository extends JpaRepository<WriteOffDocument, Long> {
    List<WriteOffDocument> findAllByOrderByDateTimeDesc();
}
