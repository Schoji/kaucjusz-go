package com.kaucjuszGo.domain.receipt.rule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

class ReceiptRulesTest {

    private final ReceiptScannerProperties properties = new ReceiptScannerProperties();
    private final HighAmountRule highAmountRule = new HighAmountRule(properties);
    private final AmountStepRule amountStepRule = new AmountStepRule(properties);
    private final OcrAmountMatchRule ocrAmountMatchRule = new OcrAmountMatchRule(properties);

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
}
