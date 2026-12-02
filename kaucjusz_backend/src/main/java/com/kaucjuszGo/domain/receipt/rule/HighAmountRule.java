package com.kaucjuszGo.domain.receipt.rule;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

@Component
public class HighAmountRule implements ReceiptRule {

    private static final String RULE_NAME = "HighAmountRule";

    private final ReceiptScannerProperties properties;

    public HighAmountRule(ReceiptScannerProperties properties) {
        this.properties = properties;
    }

    @Override
    public ReceiptRuleResult evaluate(RawReceiptExtraction extraction, ParsedReceipt parsed) {
        if (parsed == null || parsed.totalAmountGrosze() == null) {
            return ReceiptRuleResult.pass(RULE_NAME);
        }

        int total = parsed.totalAmountGrosze();
        int limit = properties.getMaxAutoApproveGrosze();
        if (total > limit) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "AMOUNT_ABOVE_AUTO_APPROVE_LIMIT",
                    "Total amount " + total + " gr exceeds auto-approve limit " + limit + " gr"
            );
        }

        return ReceiptRuleResult.pass(RULE_NAME);
    }
}
