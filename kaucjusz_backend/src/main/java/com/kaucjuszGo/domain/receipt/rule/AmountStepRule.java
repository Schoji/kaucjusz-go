package com.kaucjuszGo.domain.receipt.rule;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

@Component
public class AmountStepRule implements ReceiptRule {

    private static final String RULE_NAME = "AmountStepRule";

    private final ReceiptScannerProperties properties;

    public AmountStepRule(ReceiptScannerProperties properties) {
        this.properties = properties;
    }

    @Override
    public ReceiptRuleResult evaluate(RawReceiptExtraction extraction, ParsedReceipt parsed) {
        if (parsed == null) {
            return ReceiptRuleResult.pass(RULE_NAME);
        }

        int depositUnit = properties.getDepositUnitGrosze();
        if (parsed.depositAmountGrosze() != null && parsed.depositAmountGrosze() % depositUnit != 0) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "INVALID_DEPOSIT_UNIT",
                    "Deposit amount " + parsed.depositAmountGrosze() + " gr is not a multiple of " + depositUnit + " gr"
            );
        }

        int nonDepositUnit = properties.getNonDepositUnitGrosze();
        if (parsed.nonDepositAmountGrosze() != null && parsed.nonDepositAmountGrosze() % nonDepositUnit != 0) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "INVALID_NON_DEPOSIT_UNIT",
                    "Non-deposit amount " + parsed.nonDepositAmountGrosze() + " gr is not a multiple of " + nonDepositUnit + " gr"
            );
        }

        return ReceiptRuleResult.pass(RULE_NAME);
    }
}
