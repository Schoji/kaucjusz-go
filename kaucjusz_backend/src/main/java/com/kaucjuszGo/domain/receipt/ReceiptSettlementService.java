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
        Integer nonDepositGrosze = parsed != null ? parsed.nonDepositAmountGrosze() : null;
        Integer totalGrosze = resolveTotalGrosze(parsed);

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

        if ((depositGrosze != null && depositGrosze < 0)
                || (nonDepositGrosze != null && nonDepositGrosze < 0)
                || (totalGrosze != null && (totalGrosze < 0 || totalGrosze > MAX_SUPPORTED_DEPOSIT_GROSZE))) {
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
            ReceiptRejectionReason reason = (totalGrosze != null && totalGrosze <= 0)
                    ? ReceiptRejectionReason.ZERO_DEPOSIT
                    : ReceiptRejectionReason.VALIDATION_FAILED;
            return new FinalizeReceiptScanCommand(
                    scanId,
                    ReceiptScanStatus.ODRZUCONY,
                    barcodeHash,
                    receiptFingerprint,
                    reason,
                    storeName,
                    toZlotyAmount(totalGrosze),
                    0,
                    0,
                    printedAt,
                    fallbackMode
            );
        }

        if (totalGrosze != null && totalGrosze <= 0) {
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
                    toZlotyAmount(totalGrosze),
                    resolveBottlesCount(parsed, depositGrosze, nonDepositGrosze, totalGrosze),
                    0,
                    printedAt,
                    fallbackMode
            );
        }

        if (parsed.status() == ReceiptScanStatus.ZAAKCEPTOWANY) {
            if (totalGrosze == null) {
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

            int points = pointsCalculator.calculatePoints(totalGrosze, rewardMultiplier);
            if (points <= 0) {
                return new FinalizeReceiptScanCommand(
                        scanId,
                        ReceiptScanStatus.DO_WERYFIKACJI,
                        barcodeHash,
                        receiptFingerprint,
                        null,
                        storeName,
                        toZlotyAmount(totalGrosze),
                        estimateBottlesCount(depositGrosze, nonDepositGrosze, totalGrosze),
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
                    toZlotyAmount(totalGrosze),
                    resolveBottlesCount(parsed, depositGrosze, nonDepositGrosze, totalGrosze),
                    points,
                    printedAt,
                    fallbackMode
            );
        }

        throw new IllegalArgumentException("Unsupported analyzer receipt status: " + parsed.status());
    }

    private Integer resolveTotalGrosze(ParsedReceipt parsed) {
        if (parsed == null) {
            return null;
        }
        return parsed.totalAmountGrosze() != null ? parsed.totalAmountGrosze() : parsed.depositAmountGrosze();
    }

    private BigDecimal toZlotyAmount(Integer grosze) {
        return grosze != null ? BigDecimal.valueOf(grosze, 2) : null;
    }

    private int resolveBottlesCount(
            ParsedReceipt parsed,
            Integer depositGrosze,
            Integer nonDepositGrosze,
            Integer totalGrosze
    ) {
        if (parsed != null && parsed.totalItemsCount() != null && parsed.totalItemsCount() > 0) {
            return parsed.totalItemsCount();
        }
        return estimateBottlesCount(depositGrosze, nonDepositGrosze, totalGrosze);
    }

    private int estimateBottlesCount(Integer depositGrosze, Integer nonDepositGrosze, Integer totalGrosze) {
        int depositUnit = Math.max(1, properties.getDepositUnitGrosze());
        int nonDepositUnit = Math.max(1, properties.getNonDepositUnitGrosze());

        if (depositGrosze == null && nonDepositGrosze == null) {
            return (totalGrosze != null && totalGrosze > 0) ? totalGrosze / depositUnit : 0;
        }

        int depositCount = (depositGrosze != null && depositGrosze > 0) ? depositGrosze / depositUnit : 0;
        int nonDepositCount = (nonDepositGrosze != null && nonDepositGrosze > 0) ? nonDepositGrosze / nonDepositUnit : 0;
        return depositCount + nonDepositCount;
    }
}
