package com.kaucjuszGo.domain.receipt;

import java.io.InputStream;
import java.util.Objects;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import com.kaucjuszGo.core.config.AsyncConfig;
import com.kaucjuszGo.core.exception.DuplicateReceiptException;
import com.kaucjuszGo.domain.receipt.ReceiptAiAnalyzer.ReceiptAnalysisResult;
import com.kaucjuszGo.domain.receipt.ReceiptDeduplicationService.FinalizeReceiptScanCommand;

@Component
public class ReceiptProcessingWorker {

    private static final Logger log = LoggerFactory.getLogger(ReceiptProcessingWorker.class);

    private final ReceiptRepository receiptRepository;
    private final ReceiptImageStorage imageStorage;
    private final ReceiptAiAnalyzer receiptAiAnalyzer;
    private final ReceiptSettlementService receiptSettlementService;
    private final ReceiptDeduplicationService receiptDeduplicationService;
    private final TransactionTemplate claimTx;

    public ReceiptProcessingWorker(
            ReceiptRepository receiptRepository,
            ReceiptImageStorage imageStorage,
            ReceiptAiAnalyzer receiptAiAnalyzer,
            ReceiptSettlementService receiptSettlementService,
            ReceiptDeduplicationService receiptDeduplicationService,
            PlatformTransactionManager transactionManager
    ) {
        this.receiptRepository = Objects.requireNonNull(receiptRepository, "receiptRepository must not be null");
        this.imageStorage = Objects.requireNonNull(imageStorage, "imageStorage must not be null");
        this.receiptAiAnalyzer = Objects.requireNonNull(receiptAiAnalyzer, "receiptAiAnalyzer must not be null");
        this.receiptSettlementService = Objects.requireNonNull(
                receiptSettlementService,
                "receiptSettlementService must not be null"
        );
        this.receiptDeduplicationService = Objects.requireNonNull(
                receiptDeduplicationService,
                "receiptDeduplicationService must not be null"
        );
        this.claimTx = new TransactionTemplate(
                Objects.requireNonNull(transactionManager, "transactionManager must not be null")
        );
    }

    @Async(AsyncConfig.RECEIPT_PROCESSING_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onReceiptScanUploaded(ReceiptScanUploadedEvent event) {
        if (event == null || event.scanId() == null) {
            return;
        }
        processScan(event.scanId());
    }

    public void processScan(UUID scanId) {
        Objects.requireNonNull(scanId, "scanId must not be null");

        ClaimResult claim = claimScanForProcessing(scanId);
        if (!claim.claimed()) {
            log.debug("Skipping receipt scan {} — already claimed or finalized", scanId);
            return;
        }

        if (claim.imagePath() == null || claim.imagePath().isBlank()) {
            log.error("Claimed receipt scan {} has no imagePath stored", scanId);
            markProcessingError(scanId);
            return;
        }

        try {
            ReceiptAnalysisResult analysis;
            try (InputStream imageStream = imageStorage.open(claim.imagePath())) {
                analysis = receiptAiAnalyzer.analyze(imageStream);
            }
            receiptSettlementService.settle(scanId, analysis);
        } catch (DuplicateReceiptException ex) {
            log.info("Receipt scan {} rejected as duplicate: {}", scanId, ex.getMessage());
        } catch (Exception ex) {
            log.error("Unexpected error while processing receipt scan {}", scanId, ex);
            markProcessingError(scanId);
        }
    }

    private ClaimResult claimScanForProcessing(UUID scanId) {
        ClaimResult result = claimTx.execute(status -> {
            int updated = receiptRepository.updateReceiptEntity(
                    scanId,
                    ReceiptScanStatus.PRZETWARZANY,
                    ReceiptScanStatus.OCZEKUJACY
            );
            if (updated == 0) {
                return ClaimResult.notClaimed();
            }

            String imagePath = receiptRepository.findById(scanId)
                    .map(ReceiptEntity::getImagePath)
                    .orElse(null);
            return new ClaimResult(true, imagePath);
        });
        return result != null ? result : ClaimResult.notClaimed();
    }

    private void markProcessingError(UUID scanId) {
        try {
            receiptDeduplicationService.finalizeScan(new FinalizeReceiptScanCommand(
                    scanId,
                    ReceiptScanStatus.ODRZUCONY,
                    null,
                    null,
                    ReceiptRejectionReason.PROCESSING_ERROR,
                    null,
                    null,
                    0,
                    0,
                    null,
                    false
            ));
        } catch (Exception cleanupEx) {
            log.error("Failed to mark receipt scan {} as PROCESSING_ERROR", scanId, cleanupEx);
        }
    }

    private record ClaimResult(boolean claimed, String imagePath) {
        private static ClaimResult notClaimed() {
            return new ClaimResult(false, null);
        }
    }
}
