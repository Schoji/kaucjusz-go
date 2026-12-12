package com.kaucjuszGo.domain.receipt;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.kaucjuszGo.domain.receipt.ReceiptAiAnalyzer.ReceiptAnalysisResult;
import com.kaucjuszGo.domain.receipt.ReceiptDeduplicationService.FinalizeReceiptScanCommand;
import com.kaucjuszGo.domain.receipt.hash.ReceiptHasher.DualHashResult;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;
import com.kaucjuszGo.domain.receipt.scoring.ReceiptConfidenceScorer.ConfidenceScoreResult;
import com.kaucjuszGo.domain.transaction.PointService;
import com.kaucjuszGo.domain.transaction.TransactionType;

@Service
public class ReceiptSettlementService {

    private static final int MAX_SUPPORTED_DEPOSIT_GROSZE = 999_999;
    private static final ZoneId RECEIPT_TIME_ZONE = ZoneId.of("Europe/Warsaw");

    private final ReceiptPointsCalculator pointsCalculator;
    private final ReceiptDeduplicationService deduplicationService;
    private final PointService pointService;
    private final ReceiptScannerProperties properties;

    public ReceiptSettlementService(
            ReceiptPointsCalculator pointsCalculator,
            ReceiptDeduplicationService deduplicationService,
            PointService pointService,
            ReceiptScannerProperties properties
    ) {
        this.pointsCalculator = Objects.requireNonNull(pointsCalculator, "pointsCalculator must not be null");
        this.deduplicationService = Objects.requireNonNull(deduplicationService, "deduplicationService must not be null");
        this.pointService = Objects.requireNonNull(pointService, "pointService must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    public ReceiptEntity settle(UUID scanId, ReceiptAnalysisResult analysis) {
        Objects.requireNonNull(scanId, "scanId must not be null");
        Objects.requireNonNull(analysis, "analysis must not be null");

        FinalizeReceiptScanCommand command = buildFinalizeCommand(scanId, analysis);

        return deduplicationService.finalizeScan(command, saved -> {
            if (saved.getStatus() == ReceiptScanStatus.ZAAKCEPTOWANY && saved.getPointsAwarded() > 0) {
                pointService.awardPoints(
                        saved.getUser().getId(),
                        saved.getPointsAwarded(),
                        TransactionType.SCAN,
                        saved
                );
            }
        });
    }

    private FinalizeReceiptScanCommand buildFinalizeCommand(UUID scanId, ReceiptAnalysisResult analysis) {
        RawReceiptExtraction extraction = analysis.extraction();
        ParsedReceipt parsed = analysis.parsedReceipt();
        DualHashResult hashes = analysis.hashes();
        ConfidenceScoreResult confidenceScore = analysis.confidenceScore();

        String barcodeHash = hashes != null ? hashes.barcodeHash() : null;
        String receiptFingerprint = hashes != null ? hashes.receiptFingerprintHash() : null;
        RetailOperator operator = parsed != null ? parsed.operator() : null;
        String storeName = (operator != null && operator != RetailOperator.UNKNOWN) ? operator.name() : null;
        Instant printedAt = (parsed != null && parsed.printedDate() != null)
                ? parsed.printedDate().atStartOfDay(RECEIPT_TIME_ZONE).toInstant()
                : null;
        boolean fallbackMode = confidenceScore != null && confidenceScore.fallbackOcrMode();
        double rewardMultiplier = confidenceScore != null ? confidenceScore.rewardMultiplier() : 1.0;
        Integer depositGrosze = parsed != null ? parsed.depositAmountGrosze() : null;

        if (extraction == null || !extraction.hasBarcode() || barcodeHash == null || parsed == null) {
            return new FinalizeReceiptScanCommand(
                    scanId,
                    ReceiptScanStatus.ODRZUCONY,
                    barcodeHash,
                    receiptFingerprint,
                    ReceiptRejectionReason.UNREADABLE_BARCODE,
                    storeName,
                    null,
                    0,
                    0,
                    printedAt,
                    false
            );
        }

        if (depositGrosze != null && (depositGrosze < 0 || depositGrosze > MAX_SUPPORTED_DEPOSIT_GROSZE)) {
            return new FinalizeReceiptScanCommand(
                    scanId,
                    ReceiptScanStatus.ODRZUCONY,
                    barcodeHash,
                    receiptFingerprint,
                    ReceiptRejectionReason.VALIDATION_FAILED,
                    storeName,
                    null,
                    0,
                    0,
                    printedAt,
                    fallbackMode
            );
        }

        if (parsed.status() == ReceiptScanStatus.ODRZUCONY) {
            ReceiptRejectionReason reason = (depositGrosze != null && depositGrosze <= 0)
                    ? ReceiptRejectionReason.ZERO_DEPOSIT
                    : ReceiptRejectionReason.VALIDATION_FAILED;
            return new FinalizeReceiptScanCommand(
                    scanId,
                    ReceiptScanStatus.ODRZUCONY,
                    barcodeHash,
                    receiptFingerprint,
                    reason,
                    storeName,
                    toZlotyAmount(depositGrosze),
                    0,
                    0,
                    printedAt,
                    fallbackMode
            );
        }

        if (depositGrosze != null && depositGrosze <= 0) {
            return new FinalizeReceiptScanCommand(
                    scanId,
                    ReceiptScanStatus.ODRZUCONY,
                    barcodeHash,
                    receiptFingerprint,
                    ReceiptRejectionReason.ZERO_DEPOSIT,
                    storeName,
                    BigDecimal.ZERO.setScale(2),
                    0,
                    0,
                    printedAt,
                    fallbackMode
            );
        }

        if (parsed.status() == ReceiptScanStatus.DO_WERYFIKACJI) {
            return new FinalizeReceiptScanCommand(
                    scanId,
                    ReceiptScanStatus.DO_WERYFIKACJI,
                    barcodeHash,
                    receiptFingerprint,
                    null,
                    storeName,
                    toZlotyAmount(depositGrosze),
                    estimateBottlesCount(depositGrosze),
                    0,
                    printedAt,
                    fallbackMode
            );
        }

        if (parsed.status() == ReceiptScanStatus.ZAAKCEPTOWANY) {
            if (depositGrosze == null) {
                return new FinalizeReceiptScanCommand(
                        scanId,
                        ReceiptScanStatus.ODRZUCONY,
                        barcodeHash,
                        receiptFingerprint,
                        ReceiptRejectionReason.ZERO_DEPOSIT,
                        storeName,
                        null,
                        0,
                        0,
                        printedAt,
                        fallbackMode
                );
            }

            int points = pointsCalculator.calculatePoints(depositGrosze, rewardMultiplier);
            if (points <= 0) {
                return new FinalizeReceiptScanCommand(
                        scanId,
                        ReceiptScanStatus.DO_WERYFIKACJI,
                        barcodeHash,
                        receiptFingerprint,
                        null,
                        storeName,
                        toZlotyAmount(depositGrosze),
                        estimateBottlesCount(depositGrosze),
                        0,
                        printedAt,
                        fallbackMode
                );
            }

            return new FinalizeReceiptScanCommand(
                    scanId,
                    ReceiptScanStatus.ZAAKCEPTOWANY,
                    barcodeHash,
                    receiptFingerprint,
                    null,
                    storeName,
                    toZlotyAmount(depositGrosze),
                    estimateBottlesCount(depositGrosze),
                    points,
                    printedAt,
                    fallbackMode
            );
        }

        throw new IllegalArgumentException("Unsupported analyzer receipt status: " + parsed.status());
    }

    private BigDecimal toZlotyAmount(Integer grosze) {
        return grosze != null ? BigDecimal.valueOf(grosze, 2) : null;
    }

    private int estimateBottlesCount(Integer depositGrosze) {
        if (depositGrosze == null || depositGrosze <= 0) {
            return 0;
        }
        int depositUnit = Math.max(1, properties.getDepositUnitGrosze());
        return depositGrosze / depositUnit;
    }
}
