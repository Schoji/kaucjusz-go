package com.kaucjuszGo.domain.receipt.rule;

public record ReceiptRuleResult(
        String ruleName,
        boolean passed,
        String reasonCode,
        String details
) {
    public static ReceiptRuleResult pass(String ruleName) {
        return new ReceiptRuleResult(ruleName, true, null, null);
    }

    public static ReceiptRuleResult flag(String ruleName, String reasonCode, String details) {
        return new ReceiptRuleResult(ruleName, false, reasonCode, details);
    }
}
