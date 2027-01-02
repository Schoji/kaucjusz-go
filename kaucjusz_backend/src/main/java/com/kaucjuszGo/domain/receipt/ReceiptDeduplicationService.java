package com.kaucjuszGo.domain.receipt;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kaucjuszGo.core.exception.DuplicateReceiptException;

import jakarta.persistence.EntityNotFoundException;

@Service
public class ReceiptDeduplicationService {

    public static final String ACTIVE_BARCODE_UNIQUE_INDEX = "uq_receipt_scans_active_barcode_hash";
    private static final int SHA256_HEX_LENGTH = 64;
    private static final Set<ReceiptScanStatus> BLOCKING_STATUSES = EnumSet.of(
            ReceiptScanStatus.ZAAKCEPTOWANY,
            ReceiptScanStatus.DO_WERYFIKACJI
    );
    private static final Set<ReceiptScanStatus> FINALIZABLE_STATUSES = EnumSet.of(
            ReceiptScanStatus.OCZEKUJACY,
            ReceiptScanStatus.PRZETWARZANY
    );

    private final ReceiptRepository receiptRepository;
    private final TransactionTemplate attemptTx;
    private final TransactionTemplate requiresNewTx;

    public ReceiptDeduplicationService(
            ReceiptRepository receiptRepository,
            PlatformTransactionManager transactionManager
    ) {
        this.receiptRepository = receiptRepository;
        this.attemptTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public record FinalizeReceiptScanCommand(
            UUID scanId,
            ReceiptScanStatus targetStatus,
            String barcodeHash,
            String receiptFingerprint,
            ReceiptRejectionReason rejectionReason,
            String storeName,
            BigDecimal depositAmount,
            int bottlesCount,
            int pointsAwarded,
            Instant printedAt,
            boolean fallbackMode
    ) {
    }

    public ReceiptEntity finalizeScan(FinalizeReceiptScanCommand command) {
        return finalizeScan(command, entity -> {});
    }

    public ReceiptEntity finalizeScan(
            FinalizeReceiptScanCommand command,
            Consumer<ReceiptEntity> afterPersistInTx
    ) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("finalizeScan must not be called within an active transaction");
        }

        Objects.requireNonNull(command, "FinalizeReceiptScanCommand must not be null");
        Objects.requireNonNull(command.scanId(), "scanId must not be null");
        Objects.requireNonNull(command.targetStatus(), "targetStatus must not be null");
        Objects.requireNonNull(afterPersistInTx, "afterPersistInTx must not be null");

        String normalizedBarcodeHash = normalizeAndValidateBarcodeHash(command.barcodeHash());

        if (command.targetStatus().blocksDuplicateBarcode() && normalizedBarcodeHash == null) {
            throw new IllegalArgumentException(
                    "barcodeHash must not be null when targetStatus is " + command.targetStatus()
            );
        }

        try {
            return attemptTx.execute(status -> {
                ReceiptEntity saved = persistScanAttempt(command, normalizedBarcodeHash);
                afterPersistInTx.accept(saved);
                return saved;
            });
        } catch (DuplicateReceiptException ex) {
            markRejectedAsDuplicate(command.scanId(), normalizedBarcodeHash, command.receiptFingerprint());
            throw ex;
        } catch (DataIntegrityViolationException ex) {
            if (isActiveBarcodeUniqueViolation(ex)) {
                markRejectedAsDuplicate(command.scanId(), normalizedBarcodeHash, command.receiptFingerprint());
                throw new DuplicateReceiptException("Receipt scan with the same barcode already exists");
            }
            throw ex;
        }
    }

    private ReceiptEntity persistScanAttempt(
            FinalizeReceiptScanCommand command,
            String normalizedBarcodeHash
    ) {
        ReceiptEntity entity = receiptRepository.findById(command.scanId())
                .orElseThrow(() -> new EntityNotFoundException("Receipt scan not found: " + command.scanId()));

        if (!FINALIZABLE_STATUSES.contains(entity.getStatus())) {
            throw new IllegalStateException(
                    "Receipt scan " + command.scanId() + " is already finalized with status " + entity.getStatus()
            );
        }

        if (command.targetStatus().blocksDuplicateBarcode() && normalizedBarcodeHash != null) {
            receiptRepository.releaseUnverifiedScans(
                    normalizedBarcodeHash, entity.getUser().getId(), command.scanId());
        }

        if (command.targetStatus().blocksDuplicateBarcode()
                && normalizedBarcodeHash != null
                && receiptRepository.existsByBarcodeHashAndStatusInAndIdNot(
                        normalizedBarcodeHash,
                        BLOCKING_STATUSES,
                        command.scanId()
                )) {
            throw new DuplicateReceiptException("Paragon został już wykorzystany");
        }

        entity.setStatus(command.targetStatus());
        entity.setBarcodeHash(normalizedBarcodeHash);
        entity.setReceiptFingerprint(command.receiptFingerprint());
        entity.setRejectionReason(
                command.targetStatus() == ReceiptScanStatus.ODRZUCONY ? command.rejectionReason() : null
        );
        entity.setStoreName(command.storeName());
        entity.setDepositAmount(command.depositAmount());
        entity.setBottlesCount(command.bottlesCount());
        entity.setPointsAwarded(command.pointsAwarded());
        entity.setPrintedAt(command.printedAt());
        entity.setFallbackMode(command.fallbackMode());

        return receiptRepository.saveAndFlush(entity);
    }

    private void markRejectedAsDuplicate(
            UUID scanId,
            String normalizedBarcodeHash,
            String receiptFingerprint
    ) {
        requiresNewTx.executeWithoutResult(status -> {
            ReceiptEntity entity = receiptRepository.findById(scanId)
                    .orElseThrow(() -> new EntityNotFoundException("Receipt scan not found: " + scanId));
            if (!FINALIZABLE_STATUSES.contains(entity.getStatus())) {
                return;
            }
            entity.setStatus(ReceiptScanStatus.ODRZUCONY);
            entity.setRejectionReason(ReceiptRejectionReason.DUPLICATE_RECEIPT);
            entity.setBarcodeHash(normalizedBarcodeHash);
            entity.setReceiptFingerprint(receiptFingerprint);
            entity.setPointsAwarded(0);
            receiptRepository.saveAndFlush(entity);
        });
    }

    private static String normalizeAndValidateBarcodeHash(String barcodeHash) {
        if (barcodeHash == null) {
            return null;
        }
        String normalized = barcodeHash.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() != SHA256_HEX_LENGTH) {
            throw new IllegalArgumentException(
                    "barcodeHash must be a " + SHA256_HEX_LENGTH + "-character SHA-256 hex string"
            );
        }
        return normalized;
    }

    private static boolean isActiveBarcodeUniqueViolation(Throwable ex) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof ConstraintViolationException cve
                    && ACTIVE_BARCODE_UNIQUE_INDEX.equalsIgnoreCase(cve.getConstraintName())) {
                return true;
            }
            String message = current.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains(ACTIVE_BARCODE_UNIQUE_INDEX)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
