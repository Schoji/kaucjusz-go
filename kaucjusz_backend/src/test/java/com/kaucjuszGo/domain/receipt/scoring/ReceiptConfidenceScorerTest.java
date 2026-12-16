package com.kaucjuszGo.domain.receipt.scoring;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem.ItemCategory;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;
import com.kaucjuszGo.domain.receipt.rule.ReceiptRuleResult;
import com.kaucjuszGo.domain.receipt.scoring.ReceiptConfidenceScorer.ConfidenceScoreResult;

class ReceiptConfidenceScorerTest {

    private final ReceiptScannerProperties properties = new ReceiptScannerProperties();
    private final ReceiptConfidenceScorer scorer = new ReceiptConfidenceScorer(properties);

    @Test
    void shouldScore100ForFullyCrossCheckedReceipt() {
        var extraction = new RawReceiptExtraction(
                "201005802016501240264859", "CODE_128", null, 2230, "PLN 22.30",
                "Lidl sp. z o.o. 03-PAZ-2026", RetailOperator.LIDL,
                LocalDate.of(2026, 10, 3), null, "TOMRA-9", null, null
        );
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230,
                LocalDate.of(2026, 10, 3), null, "TOMRA-9", null, null
        );
        List<ReceiptRuleResult> allPassed = List.of(
                ReceiptRuleResult.pass("HighAmountRule"),
                ReceiptRuleResult.pass("AmountStepRule"),
                ReceiptRuleResult.pass("OcrAmountMatchRule"),
                ReceiptRuleResult.pass("ReceiptDateRule"),
                ReceiptRuleResult.pass("OperatorConsistencyRule")
        );

        ConfidenceScoreResult result = scorer.evaluate(extraction, parsed, allPassed);

        assertEquals(100, result.score());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, result.recommendedStatus());
        assertFalse(result.fallbackOcrMode());
        assertEquals(1.0, result.rewardMultiplier());
    }

    @Test
    void shouldRecommendVerificationForHighAmountEvenWithFullOcrMatch() {
        var extraction = new RawReceiptExtraction(
                "201000702189501691150423", "CODE_128", null, 19020, "PLN 190.20",
                "Lidl sp. z o.o. 20-PAZ-2026", RetailOperator.LIDL,
                LocalDate.of(2026, 10, 20), null, "TOMRA-9", null, null
        );
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000702189501691150423", 18950, 70, 19020,
                LocalDate.of(2026, 10, 20), null, "TOMRA-9", null, null
        );
        List<ReceiptRuleResult> rules = List.of(
                ReceiptRuleResult.flag("HighAmountRule", "AMOUNT_ABOVE_AUTO_APPROVE_LIMIT", "Exceeds 15000 gr"),
                ReceiptRuleResult.pass("OcrAmountMatchRule"),
                ReceiptRuleResult.pass("ReceiptDateRule"),
                ReceiptRuleResult.pass("OperatorConsistencyRule")
        );

        ConfidenceScoreResult result = scorer.evaluate(extraction, parsed, rules);

        assertEquals(65, result.score());
        assertEquals(ReceiptScanStatus.DO_WERYFIKACJI, result.recommendedStatus());
    }

    @Test
    void shouldDemoteToVerificationWithoutRejectingOnSingleOcrAmountMismatch() {
        var extraction = new RawReceiptExtraction("201005802016501240264859", "CODE_128", null, 5000, "PLN 50.00");
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230
        );
        List<ReceiptRuleResult> rules = List.of(
                ReceiptRuleResult.flag("OcrAmountMatchRule", "OCR_AMOUNT_MISMATCH", "Differs")
        );

        ConfidenceScoreResult result = scorer.evaluate(extraction, parsed, rules);

        assertEquals(35, result.score());
        assertEquals(ReceiptScanStatus.DO_WERYFIKACJI, result.recommendedStatus());
    }

    @Test
    void shouldRejectWhenMultipleSevereFraudFlagsDropScoreBelowThreshold() {
        var extraction = new RawReceiptExtraction(
                "201005802016501240264859", "CODE_128", null, 5000, "PLN 50.00",
                "Biedronka", RetailOperator.BIEDRONKA, LocalDate.of(2027, 1, 1), null, null, null, null
        );
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230
        );
        List<ReceiptRuleResult> rules = List.of(
                ReceiptRuleResult.flag("OperatorConsistencyRule", "OPERATOR_MISMATCH", "LIDL vs BIEDRONKA"),
                ReceiptRuleResult.flag("ReceiptDateRule", "RECEIPT_DATE_IN_FUTURE", "Future date")
        );

        ConfidenceScoreResult result = scorer.evaluate(extraction, parsed, rules);

        assertEquals(0, result.score());
        assertEquals(ReceiptScanStatus.ODRZUCONY, result.recommendedStatus());
    }

    @Test
    void shouldScoreFallbackUnknownChainWithOcrAmountAndLowerRewardMultiplier() {
        var extraction = new RawReceiptExtraction("777000111222333444555666", "CODE_128", null, 1550, "15,50 zl");
        var parsed = new ParsedReceipt(
                RetailOperator.UNKNOWN, ReceiptScanStatus.DO_WERYFIKACJI,
                "777000111222333444555666", 1550, 0, 1550
        );

        ConfidenceScoreResult result = scorer.evaluate(extraction, parsed, List.of());

        assertEquals(45, result.score());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, result.recommendedStatus());
        assertTrue(result.fallbackOcrMode());
        assertEquals(0.5, result.rewardMultiplier());
    }

    @Test
    void shouldNotAutoApproveFallbackWhenRuleFlags() {
        var extraction = new RawReceiptExtraction("777000111222333444555666", "CODE_128", null, 19500, "195,00 zl");
        var parsed = new ParsedReceipt(
                RetailOperator.UNKNOWN, ReceiptScanStatus.DO_WERYFIKACJI,
                "777000111222333444555666", 19500, 0, 19500
        );
        List<ReceiptRuleResult> rules = List.of(
                ReceiptRuleResult.flag("HighAmountRule", "AMOUNT_ABOVE_AUTO_APPROVE_LIMIT", "Exceeds 15000 gr")
        );

        ReceiptScannerProperties lenientRejectProps = new ReceiptScannerProperties();
        lenientRejectProps.setRejectBelowScore(10);
        ConfidenceScoreResult verificationResult = new ReceiptConfidenceScorer(lenientRejectProps)
                .evaluate(extraction, parsed, rules);

        assertEquals(10, verificationResult.score());
        assertEquals(ReceiptScanStatus.DO_WERYFIKACJI, verificationResult.recommendedStatus());
        assertTrue(verificationResult.fallbackOcrMode());

        ConfidenceScoreResult rejectedResult = scorer.evaluate(extraction, parsed, rules);

        assertEquals(10, rejectedResult.score());
        assertEquals(ReceiptScanStatus.ODRZUCONY, rejectedResult.recommendedStatus());
    }

    @Test
    void shouldKeepVerificationStatusWithZeroScoreWhenNoBarcodeFound() {
        var extraction = new RawReceiptExtraction(null, null);
        var parsed = new ParsedReceipt(
                RetailOperator.UNKNOWN, ReceiptScanStatus.DO_WERYFIKACJI,
                null, null, null, null
        );

        ConfidenceScoreResult result = scorer.evaluate(extraction, parsed, List.of());

        assertEquals(0, result.score());
        assertEquals(ReceiptScanStatus.DO_WERYFIKACJI, result.recommendedStatus());
        assertEquals(0.0, result.rewardMultiplier());
    }

    @Test
    void shouldBoostKauflandWhenItemsOrSummaryConfirmAmountAndPenalizeMismatch() {
        var parsed = new ParsedReceipt(
                RetailOperator.KAUFLAND, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9670484904184040068001027286", 2400, 0, 2400,
                LocalDate.of(2026, 10, 23), null, "RVM-1", null, "28380"
        );
        var withItems = new RawReceiptExtraction(
                parsed.rawBarcode(), "CODE_128", null, 2400, "24,00",
                "Kaufland", RetailOperator.KAUFLAND, LocalDate.of(2026, 10, 23), null, "RVM-1", null, "28380",
                List.of(new ReceiptLineItem(ItemCategory.CRATE, "SKRZYNKA", 3, 2400, true)), 3, 2400
        );
        var withSummaryOnly = new RawReceiptExtraction(
                parsed.rawBarcode(), "CODE_128", null, 2400, "24,00",
                "Kaufland", RetailOperator.KAUFLAND, LocalDate.of(2026, 10, 23), null, "RVM-1", null, "28380",
                List.of(), 3, 2400
        );

        assertEquals(95, scorer.evaluate(withItems, parsed, List.of()).score());
        assertEquals(90, scorer.evaluate(withSummaryOnly, parsed, List.of()).score());

        ConfidenceScoreResult flagged = scorer.evaluate(withSummaryOnly, parsed, List.of(
                ReceiptRuleResult.flag("ItemsSumRule", "ITEMS_SUM_MISMATCH", "Differs")
        ));
        assertEquals(55, flagged.score());
        assertEquals(ReceiptScanStatus.DO_WERYFIKACJI, flagged.recommendedStatus());
    }
}
