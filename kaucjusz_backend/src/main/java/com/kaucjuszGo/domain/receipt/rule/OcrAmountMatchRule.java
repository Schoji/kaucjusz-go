package com.kaucjuszGo.domain.receipt.rule;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

@Component
public class OcrAmountMatchRule implements ReceiptRule {

    private static final String RULE_NAME = "OcrAmountMatchRule";

    private final ReceiptScannerProperties properties;

    public OcrAmountMatchRule(ReceiptScannerProperties properties) {
        this.properties = properties;
    }

    @Override
    public ReceiptRuleResult evaluate(RawReceiptExtraction extraction, ParsedReceipt parsed) {
        if (extraction == null || !extraction.hasOcrAmount()
                || parsed == null || parsed.totalAmountGrosze() == null) {
            return ReceiptRuleResult.pass(RULE_NAME);
        }

        int barcodeTotal = parsed.totalAmountGrosze();
        int ocrTotal = extraction.ocrAmountGrosze();
        int diff = Math.abs(barcodeTotal - ocrTotal);
        int maxAllowedDiff = properties.getMaxOcrAmountDiffGrosze();

        if (diff > maxAllowedDiff) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "OCR_AMOUNT_MISMATCH",
                    "Barcode total " + barcodeTotal + " gr differs from OCR amount " + ocrTotal + " gr"
            );
        }

        return ReceiptRuleResult.pass(RULE_NAME);
    }
}
