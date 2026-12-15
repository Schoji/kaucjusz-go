package com.kaucjuszGo.domain.receipt;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReceiptRepository extends JpaRepository<ReceiptEntity, UUID> {
    boolean existsByBarcodeHashAndStatusInAndIdNot(String barcodeHash, Collection<ReceiptScanStatus> statuses, UUID excludedId);

    Optional<ReceiptEntity> findByIdAndUser_Id(UUID id, UUID userId);

    Page<ReceiptEntity> findByUser_Id(UUID userId, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ReceiptEntity r SET r.status = :processing WHERE r.id = :id AND r.status = :pending")
    int updateReceiptEntity(@Param("id") UUID id, @Param("processing") ReceiptScanStatus processing, @Param("pending") ReceiptScanStatus pending);

    List<ReceiptEntity> findTop100ByImagePathIsNotNullAndScannedAtBeforeOrderByScannedAtAsc(Instant cutoff);
}
