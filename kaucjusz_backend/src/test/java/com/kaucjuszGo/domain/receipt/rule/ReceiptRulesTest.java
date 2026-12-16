package com.kaucjuszGo.domain.receipt.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem.ItemCategory;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

class ReceiptRulesTest {

    private final ReceiptScannerProperties properties = new ReceiptScannerProperties();
    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);
    private final HighAmountRule highAmountRule = new HighAmountRule(properties);
    private final AmountStepRule amountStepRule = new AmountStepRule(properties);
    private final OcrAmountMatchRule ocrAmountMatchRule = new OcrAmountMatchRule(properties);
    private final ReceiptDateRule receiptDateRule = new ReceiptDateRule(properties, fixedClock);
    private final OperatorConsistencyRule operatorConsistencyRule = new OperatorConsistencyRule();
    private final ItemsSumRule itemsSumRule = new ItemsSumRule(properties);

    @Test
    void highAmountRuleShouldPassUpToConfiguredLimit() {
        var extraction = new RawReceiptExtraction("201005802016501240264859", "CODE_128");
        var atLimit = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 15000, 0, 15000
        );

        ReceiptRuleResult result = highAmountRule.evaluate(extraction, atLimit);

        assertTrue(result.passed());
    }

    @Test
    void highAmountRuleShouldFlagAboveConfiguredLimit() {
        var extraction = new RawReceiptExtraction("201000702189501691150423", "CODE_128");
        var aboveLimit = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000702189501691150423", 18950, 70, 19020
        );

        ReceiptRuleResult result = highAmountRule.evaluate(extraction, aboveLimit);

        assertFalse(result.passed());
        assertEquals("AMOUNT_ABOVE_AUTO_APPROVE_LIMIT", result.reasonCode());
    }

    @Test
    void amountStepRuleShouldPassForValidDepositAndNonDepositMultiples() {
        var extraction = new RawReceiptExtraction("201005802016501240264859", "CODE_128");
        var valid = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230
        );

        ReceiptRuleResult result = amountStepRule.evaluate(extraction, valid);

        assertTrue(result.passed());
    }

    @Test
    void amountStepRuleShouldFlagInvalidDepositUnit() {
        var extraction = new RawReceiptExtraction("201000002012371240264859", "CODE_128");
        var invalid = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000002012371240264859", 1237, 0, 1237
        );

        ReceiptRuleResult result = amountStepRule.evaluate(extraction, invalid);

        assertFalse(result.passed());
        assertEquals("INVALID_DEPOSIT_UNIT", result.reasonCode());
    }

    @Test
    void amountStepRuleShouldFlagInvalidNonDepositUnit() {
        var extraction = new RawReceiptExtraction("201000152010001240264859", "CODE_128");
        var invalid = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000152010001240264859", 1000, 15, 1015
        );

        ReceiptRuleResult result = amountStepRule.evaluate(extraction, invalid);

        assertFalse(result.passed());
        assertEquals("INVALID_NON_DEPOSIT_UNIT", result.reasonCode());
    }

    @Test
    void ocrAmountMatchRuleShouldPassWhenOcrIsMissingOrMatches() {
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230
        );

        var withoutOcr = new RawReceiptExtraction("201005802016501240264859", "CODE_128");
        var matchingOcr = new RawReceiptExtraction("201005802016501240264859", "CODE_128", null, 2230, "PLN 22.30");

        assertTrue(ocrAmountMatchRule.evaluate(withoutOcr, parsed).passed());
        assertTrue(ocrAmountMatchRule.evaluate(matchingOcr, parsed).passed());
    }

    @Test
    void ocrAmountMatchRuleShouldFlagWhenBarcodeAndOcrAmountsDiffer() {
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230
        );
        var mismatchedOcr = new RawReceiptExtraction("201005802016501240264859", "CODE_128", null, 5000, "PLN 50.00");

        ReceiptRuleResult result = ocrAmountMatchRule.evaluate(mismatchedOcr, parsed);

        assertFalse(result.passed());
        assertEquals("OCR_AMOUNT_MISMATCH", result.reasonCode());
    }

    @Test
    void receiptDateRuleShouldPassForRecentValidReceiptAndMissingDates() {
        var recent = new ParsedReceipt(
                RetailOperator.BIEDRONKA, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9841206925861179284504101805", 1800, 0, 1800,
                LocalDate.of(2026, 10, 24), LocalDate.of(2027, 2, 21), null, null, null
        );
        var noDate = new ParsedReceipt(
                RetailOperator.DINO, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9803770142779156695912550273", 12550, 0, 12550
        );

        assertTrue(receiptDateRule.evaluate(null, recent).passed());
        assertTrue(receiptDateRule.evaluate(null, noDate).passed());
    }

    @Test
    void receiptDateRuleShouldFlagOldFutureAndExpiredReceipts() {
        var tooOld = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230,
                LocalDate.of(2026, 1, 10), null, null, null, null
        );
        var inFuture = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230,
                LocalDate.of(2026, 12, 20), null, null, null, null
        );
        var expired = new ParsedReceipt(
                RetailOperator.BIEDRONKA, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9841206925861179284504101805", 1800, 0, 1800,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 1), null, null, null
        );

        assertEquals("RECEIPT_TOO_OLD", receiptDateRule.evaluate(null, tooOld).reasonCode());
        assertEquals("RECEIPT_DATE_IN_FUTURE", receiptDateRule.evaluate(null, inFuture).reasonCode());
        assertEquals("RECEIPT_EXPIRED", receiptDateRule.evaluate(null, expired).reasonCode());
    }

    @Test
    void operatorConsistencyRuleShouldPassOnMatchAndFlagOnMismatch() {
        var parsedLidl = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230
        );
        var matchingOcr = new RawReceiptExtraction(
                "201005802016501240264859", "CODE_128", null, 2230, "PLN 22.30",
                "Lidl sp. z o.o.", RetailOperator.LIDL, null, null, null, null, null
        );
        var mismatchedOcr = new RawReceiptExtraction(
                "201005802016501240264859", "CODE_128", null, 2230, "PLN 22.30",
                "Biedronka Jeronimo Martins", RetailOperator.BIEDRONKA, null, null, null, null, null
        );

        assertTrue(operatorConsistencyRule.evaluate(matchingOcr, parsedLidl).passed());

        ReceiptRuleResult mismatch = operatorConsistencyRule.evaluate(mismatchedOcr, parsedLidl);
        assertFalse(mismatch.passed());
        assertEquals("OPERATOR_MISMATCH", mismatch.reasonCode());
    }

    @Test
    void itemsSumRuleShouldPassWhenMatchingOrIncompleteOcr() {
        var parsed = new ParsedReceipt(
                RetailOperator.BIEDRONKA, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9866090138461179239779204155", 4150, 0, 4150
        );
        var matching = new RawReceiptExtraction(
                parsed.rawBarcode(), "CODE_128", null, 4150, "PLN 41.50",
                null, null, null, null, null, null, null,
                List.of(
                        new ReceiptLineItem(ItemCategory.CAN, "PUSZKA", 38, 1900, true),
                        new ReceiptLineItem(ItemCategory.PET_BOTTLE, "BUT. PLASTIKOWA", 45, 2250, true)
                ),
                83, 4150
        );
        var partialOcr = new RawReceiptExtraction(
                parsed.rawBarcode(), "CODE_128", null, 4150, "PLN 41.50",
                null, null, null, null, null, null, null,
                List.of(new ReceiptLineItem(ItemCategory.CAN, "PUSZKA", 38, 1900, true)),
                null, null
        );

        assertTrue(itemsSumRule.evaluate(matching, parsed).passed());
        assertTrue(itemsSumRule.evaluate(partialOcr, parsed).passed());
    }

    @Test
    void itemsSumRuleShouldFlagWhenItemsExceedTotalOrCompleteListDisagreesOrSummaryDiffers() {
        var parsed = new ParsedReceipt(
                RetailOperator.KAUFLAND, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9670484904184040068001027286", 2400, 0, 2400
        );
        var exceedsTotal = new RawReceiptExtraction(
                parsed.rawBarcode(), "CODE_128", null, 2400, "24,00",
                null, null, null, null, null, null, null,
                List.of(new ReceiptLineItem(ItemCategory.CRATE, "SKRZYNKA", 4, 3200, true)),
                null, null
        );
        var completeButLower = new RawReceiptExtraction(
                parsed.rawBarcode(), "CODE_128", null, 2400, "24,00",
                null, null, null, null, null, null, null,
                List.of(new ReceiptLineItem(ItemCategory.CRATE, "SKRZYNKA", 2, 1600, true)),
                2, null
        );
        var summaryMismatch = new RawReceiptExtraction(
                parsed.rawBarcode(), "CODE_128", null, 2400, "24,00",
                null, null, null, null, null, null, null,
                List.of(), 3, 7200
        );

        assertEquals("ITEMS_SUM_MISMATCH", itemsSumRule.evaluate(exceedsTotal, parsed).reasonCode());
        assertEquals("ITEMS_SUM_MISMATCH", itemsSumRule.evaluate(completeButLower, parsed).reasonCode());
        assertEquals("ITEMS_SUM_MISMATCH", itemsSumRule.evaluate(summaryMismatch, parsed).reasonCode());
    }
}
