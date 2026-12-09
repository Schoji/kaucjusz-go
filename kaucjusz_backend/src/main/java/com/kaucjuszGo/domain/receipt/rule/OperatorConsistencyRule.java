package com.kaucjuszGo.domain.receipt.rule;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

@Component
public class OperatorConsistencyRule implements ReceiptRule {

    private static final String RULE_NAME = "OperatorConsistencyRule";

    @Override
    public ReceiptRuleResult evaluate(RawReceiptExtraction extraction, ParsedReceipt parsed) {
        if (extraction == null || parsed == null) {
            return ReceiptRuleResult.pass(RULE_NAME);
        }

        RetailOperator barcodeOperator = parsed.operator();
        RetailOperator ocrOperator = extraction.ocrDetectedOperator();

        if (barcodeOperator == null || barcodeOperator == RetailOperator.UNKNOWN
                || ocrOperator == null || ocrOperator == RetailOperator.UNKNOWN) {
            return ReceiptRuleResult.pass(RULE_NAME);
        }

        if (barcodeOperator != ocrOperator) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "OPERATOR_MISMATCH",
                    "Barcode indicates " + barcodeOperator + " but full receipt OCR detected " + ocrOperator
            );
        }

        return ReceiptRuleResult.pass(RULE_NAME);
    }
}
