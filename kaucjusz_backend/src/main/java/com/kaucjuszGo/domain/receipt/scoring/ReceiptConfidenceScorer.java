package com.kaucjuszGo.domain.receipt.scoring;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;
import com.kaucjuszGo.domain.receipt.rule.ReceiptRuleResult;

@Component
public class ReceiptConfidenceScorer {

    private static final int BASE_KNOWN_BARCODE_SCORE = 80;
    private static final int BASE_OCR_ONLY_KNOWN_SCORE = 75;
    private static final int BASE_FALLBACK_WITH_OCR_SCORE = 45;
    private static final int BASE_FALLBACK_BARCODE_ONLY_SCORE = 35;

    private static final int BONUS_OCR_AMOUNT_CONFIRMED = 10;
    private static final int BONUS_OCR_OPERATOR_CONFIRMED = 5;
    private static final int BONUS_VALID_DATE_CONFIRMED = 5;
    private static final int BONUS_ITEMS_SUM_CONFIRMED_KAUFLAND = 10;
    private static final int BONUS_ITEMS_SUM_CONFIRMED = 5;
    private static final int BONUS_SUMMARY_AMOUNT_CONFIRMED = 5;

    private final ReceiptScannerProperties properties;

    public ReceiptConfidenceScorer(ReceiptScannerProperties properties) {
        this.properties = properties;
    }

    public record ScoreAdjustment(String code, int delta, String reason) {
    }

    public record ConfidenceScoreResult(
            int score,
            ReceiptScanStatus recommendedStatus,
            boolean fallbackOcrMode,
            double rewardMultiplier,
            List<ScoreAdjustment> breakdown
    ) {
        public ConfidenceScoreResult {
            breakdown = breakdown == null ? List.of() : List.copyOf(breakdown);
        }
    }

    public ConfidenceScoreResult evaluate(
            RawReceiptExtraction extraction,
            ParsedReceipt parsed,
            List<ReceiptRuleResult> ruleResults
    ) {
        List<ScoreAdjustment> breakdown = new ArrayList<>();

        if (parsed == null || extraction == null || !extraction.hasBarcode()) {
            breakdown.add(new ScoreAdjustment("NO_BARCODE", 0, "Nie odczytano kodu kreskowego ze zdjecia"));
            return new ConfidenceScoreResult(0, ReceiptScanStatus.DO_WERYFIKACJI, false, 0.0, breakdown);
        }

        if (parsed.status() == ReceiptScanStatus.ODRZUCONY) {
            breakdown.add(new ScoreAdjustment("PARSER_REJECTED", 0, "Parser odrzucil paragon (np. kwota 0,00 zl)"));
            return new ConfidenceScoreResult(0, ReceiptScanStatus.ODRZUCONY, false, 0.0, breakdown);
        }

        boolean fallbackOcrMode = parsed.operator() == RetailOperator.UNKNOWN
                && parsed.depositAmountGrosze() != null
                && parsed.depositAmountGrosze() > 0
                && parsed.totalAmountGrosze() != null
                && extraction.hasOcrAmount();

        int score;
        if (parsed.operator() == RetailOperator.UNKNOWN) {
            if (fallbackOcrMode) {
                score = BASE_FALLBACK_WITH_OCR_SCORE;
                breakdown.add(new ScoreAdjustment("BASE_FALLBACK_OCR", score,
                        "Nieznany format kodu — kwota awaryjnie z OCR (KGO-64)"));
            } else {
                score = BASE_FALLBACK_BARCODE_ONLY_SCORE;
                breakdown.add(new ScoreAdjustment("BASE_FALLBACK_BARCODE", score,
                        "Nieznany format kodu bez kwoty z OCR"));
            }
        } else if (parsed.status() == ReceiptScanStatus.DO_WERYFIKACJI) {
            score = BASE_FALLBACK_BARCODE_ONLY_SCORE;
            breakdown.add(new ScoreAdjustment("BASE_OPERATOR_UNPARSED", score,
                    "Rozpoznano siec (" + parsed.operator() + "), brak pewnej kwoty"));
        } else if (parsed.operator() == RetailOperator.KAUFLAND) {
            score = BASE_OCR_ONLY_KNOWN_SCORE;
            breakdown.add(new ScoreAdjustment("BASE_KNOWN_OCR_OPERATOR", score,
                    "Rozpoznano siec " + parsed.operator() + " (kwota z paska OCR)"));
        } else {
            score = BASE_KNOWN_BARCODE_SCORE;
            breakdown.add(new ScoreAdjustment("BASE_KNOWN_BARCODE", score,
                    "Rozpoznano siec " + parsed.operator() + " i kwote z kodu"));
        }

        boolean ocrMatchPassed = isRulePassed(ruleResults, "OcrAmountMatchRule");
        if (parsed.operator() != RetailOperator.UNKNOWN
                && parsed.operator() != RetailOperator.KAUFLAND
                && extraction.hasOcrAmount()
                && parsed.totalAmountGrosze() != null
                && ocrMatchPassed) {
            score += BONUS_OCR_AMOUNT_CONFIRMED;
            breakdown.add(new ScoreAdjustment("BONUS_OCR_AMOUNT_MATCH", BONUS_OCR_AMOUNT_CONFIRMED,
                    "Kwota z kodu potwierdzona przez OCR paska"));
        }

        boolean operatorRulePassed = isRulePassed(ruleResults, "OperatorConsistencyRule");
        if (extraction.ocrDetectedOperator() != null
                && extraction.ocrDetectedOperator() == parsed.operator()
                && operatorRulePassed) {
            score += BONUS_OCR_OPERATOR_CONFIRMED;
            breakdown.add(new ScoreAdjustment("BONUS_OCR_OPERATOR_MATCH", BONUS_OCR_OPERATOR_CONFIRMED,
                    "Siec z kodu potwierdzona w tekscie paragonu"));
        }

        boolean dateRulePassed = isRulePassed(ruleResults, "ReceiptDateRule");
        if ((parsed.printedDate() != null || parsed.validUntilDate() != null) && dateRulePassed) {
            score += BONUS_VALID_DATE_CONFIRMED;
            breakdown.add(new ScoreAdjustment("BONUS_DATE_VERIFIED", BONUS_VALID_DATE_CONFIRMED,
                    "Zweryfikowana aktualna data paragonu"));
        }

        boolean itemsRulePassed = isRulePassed(ruleResults, "ItemsSumRule");
        if (parsed.operator() != RetailOperator.UNKNOWN
                && parsed.totalAmountGrosze() != null
                && itemsRulePassed) {
            int maxDiff = properties.getMaxOcrAmountDiffGrosze();
            int total = parsed.totalAmountGrosze();
            if (extraction.hasItems() && Math.abs(extraction.itemsSumGrosze() - total) <= maxDiff) {
                int bonus = parsed.operator() == RetailOperator.KAUFLAND
                        ? BONUS_ITEMS_SUM_CONFIRMED_KAUFLAND
                        : BONUS_ITEMS_SUM_CONFIRMED;
                score += bonus;
                breakdown.add(new ScoreAdjustment("BONUS_ITEMS_SUM_MATCH", bonus,
                        "Suma odczytanych pozycji potwierdza kwote paragonu"));
            } else if (extraction.printedSummaryAmountGrosze() != null
                    && Math.abs(extraction.printedSummaryAmountGrosze() - total) <= maxDiff) {
                score += BONUS_SUMMARY_AMOUNT_CONFIRMED;
                breakdown.add(new ScoreAdjustment("BONUS_SUMMARY_AMOUNT_MATCH", BONUS_SUMMARY_AMOUNT_CONFIRMED,
                        "Wiersz podsumowania z pelnego OCR potwierdza kwote paragonu"));
            }
        }

        boolean anyRuleFlagged = false;
        if (ruleResults != null) {
            for (ReceiptRuleResult result : ruleResults) {
                if (!result.passed()) {
                    anyRuleFlagged = true;
                    int penalty = penaltyForReason(result.reasonCode());
                    score += penalty;
                    breakdown.add(new ScoreAdjustment(
                            result.reasonCode(),
                            penalty,
                            result.ruleName() + ": " + result.details()
                    ));
                }
            }
        }

        int finalScore = Math.max(0, Math.min(100, score));
        ReceiptScanStatus recommendedStatus = resolveStatus(parsed.status(), finalScore, anyRuleFlagged, fallbackOcrMode);
        double rewardMultiplier = fallbackOcrMode ? properties.getFallbackRewardMultiplier() : 1.0;

        return new ConfidenceScoreResult(finalScore, recommendedStatus, fallbackOcrMode, rewardMultiplier, breakdown);
    }

    private ReceiptScanStatus resolveStatus(
            ReceiptScanStatus parserStatus,
            int score,
            boolean anyRuleFlagged,
            boolean fallbackOcrMode
    ) {
        if (anyRuleFlagged && score < properties.getRejectBelowScore()) {
            return ReceiptScanStatus.ODRZUCONY;
        }
        if (fallbackOcrMode && !anyRuleFlagged && score >= properties.getRejectBelowScore()) {
            return ReceiptScanStatus.ZAAKCEPTOWANY;
        }
        if (parserStatus == ReceiptScanStatus.DO_WERYFIKACJI) {
            return ReceiptScanStatus.DO_WERYFIKACJI;
        }
        if (score >= properties.getAutoApproveMinScore()) {
            return ReceiptScanStatus.ZAAKCEPTOWANY;
        }
        if (score >= properties.getRejectBelowScore()) {
            return ReceiptScanStatus.DO_WERYFIKACJI;
        }
        return ReceiptScanStatus.ODRZUCONY;
    }

    private static int penaltyForReason(String reasonCode) {
        if (reasonCode == null) {
            return -30;
        }
        return switch (reasonCode) {
            case "AMOUNT_ABOVE_AUTO_APPROVE_LIMIT" -> -35;
            case "INVALID_DEPOSIT_UNIT", "INVALID_NON_DEPOSIT_UNIT" -> -40;
            case "OCR_AMOUNT_MISMATCH" -> -45;
            case "ITEMS_SUM_MISMATCH" -> -30;
            case "RECEIPT_TOO_OLD", "RECEIPT_EXPIRED" -> -40;
            case "RECEIPT_DATE_IN_FUTURE" -> -50;
            case "OPERATOR_MISMATCH" -> -55;
            default -> -30;
        };
    }

    private static boolean isRulePassed(List<ReceiptRuleResult> ruleResults, String ruleName) {
        if (ruleResults == null) {
            return true;
        }
        return ruleResults.stream()
                .filter(r -> ruleName.equals(r.ruleName()))
                .allMatch(ReceiptRuleResult::passed);
    }
}
