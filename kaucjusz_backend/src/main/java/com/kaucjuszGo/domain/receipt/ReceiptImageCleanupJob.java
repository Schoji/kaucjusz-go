package com.kaucjuszGo.domain.receipt;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class ReceiptImageCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ReceiptImageCleanupJob.class);
    private static final int BATCH_SIZE = 100;

    private final ReceiptRepository receiptRepository;
    private final ReceiptImageStorage imageStorage;
    private final ReceiptScannerProperties properties;
    private final Clock clock;
    private final TransactionTemplate cleanupTx;

    ReceiptImageCleanupJob(
            ReceiptRepository receiptRepository,
            ReceiptImageStorage imageStorage,
            ReceiptScannerProperties properties,
            PlatformTransactionManager transactionManager
    ) {
        this(receiptRepository, imageStorage, properties, Clock.systemUTC(), transactionManager);
    }

    @Autowired
    public ReceiptImageCleanupJob(
            ReceiptRepository receiptRepository,
            ReceiptImageStorage imageStorage,
            ReceiptScannerProperties properties,
            Clock clock,
            PlatformTransactionManager transactionManager
    ) {
        this.receiptRepository = Objects.requireNonNull(receiptRepository, "receiptRepository must not be null");
        this.imageStorage = Objects.requireNonNull(imageStorage, "imageStorage must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.cleanupTx = new TransactionTemplate(
                Objects.requireNonNull(transactionManager, "transactionManager must not be null")
        );
    }

    @Scheduled(cron = "${kaucjusz.receipt.cleanup-cron:0 0 3 * * *}")
    public void runScheduledCleanup() {
        cleanupExpiredImages();
    }

    public int cleanupExpiredImages() {
        Instant now = clock.instant();
        Instant cutoff = now.minus(Duration.ofDays(properties.getImageRetentionDays()));

        int cleanedTotal = 0;
        int failedTotal = 0;
        Set<UUID> failedIds = new HashSet<>();

        while (true) {
            List<ReceiptEntity> batch = receiptRepository
                    .findTop100ByImagePathIsNotNullAndScannedAtBeforeOrderByScannedAtAsc(cutoff);
            if (batch.isEmpty()) {
                break;
            }

            int cleanedInBatch = 0;
            for (ReceiptEntity scan : batch) {
                UUID scanId = scan.getId();
                if (failedIds.contains(scanId)) {
                    continue;
                }

                String imagePath = scan.getImagePath();
                if (imagePath == null || imagePath.isBlank()) {
                    markImageDeleted(scanId, clock.instant());
                    cleanedInBatch++;
                    cleanedTotal++;
                    continue;
                }

                try {
                    imageStorage.deleteIfExists(imagePath);
                    markImageDeleted(scanId, clock.instant());
                    cleanedInBatch++;
                    cleanedTotal++;
                } catch (IOException | RuntimeException ex) {
                    failedIds.add(scanId);
                    failedTotal++;
                    log.warn(
                            "Failed to delete expired receipt image [scanId={}, path={}]",
                            scanId,
                            imagePath,
                            ex
                    );
                }
            }

            if (cleanedInBatch == 0 || batch.size() < BATCH_SIZE) {
                break;
            }
        }

        if (cleanedTotal > 0 || failedTotal > 0) {
            log.info(
                    "Expired receipt image cleanup finished [retentionDays={}, cleaned={}, failed={}]",
                    properties.getImageRetentionDays(),
                    cleanedTotal,
                    failedTotal
            );
        }

        return cleanedTotal;
    }

    private void markImageDeleted(UUID scanId, Instant deletedAt) {
        cleanupTx.executeWithoutResult(status -> receiptRepository.findById(scanId).ifPresent(entity -> {
            entity.setImagePath(null);
            entity.setImageDeletedAt(deletedAt);
            receiptRepository.saveAndFlush(entity);
        }));
    }
}
