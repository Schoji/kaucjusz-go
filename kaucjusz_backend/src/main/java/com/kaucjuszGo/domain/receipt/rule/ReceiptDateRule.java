package com.kaucjuszGo.domain.receipt.rule;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

@Component
public class ReceiptDateRule implements ReceiptRule {

    private static final String RULE_NAME = "ReceiptDateRule";

    private final ReceiptScannerProperties properties;
    private final Clock clock;

    @Autowired
    public ReceiptDateRule(ReceiptScannerProperties properties) {
        this(properties, Clock.systemDefaultZone());
    }

    public ReceiptDateRule(ReceiptScannerProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public ReceiptRuleResult evaluate(RawReceiptExtraction extraction, ParsedReceipt parsed) {
        LocalDate printedDate = parsed != null && parsed.printedDate() != null
                ? parsed.printedDate()
                : (extraction != null ? extraction.printedDate() : null);

        LocalDate validUntilDate = parsed != null && parsed.validUntilDate() != null
                ? parsed.validUntilDate()
                : (extraction != null ? extraction.validUntilDate() : null);

        LocalDate today = LocalDate.now(clock);

        if (printedDate != null) {
            LocalDate maxAllowedFuture = today.plusDays(properties.getMaxFutureDays());
            if (printedDate.isAfter(maxAllowedFuture)) {
                return ReceiptRuleResult.flag(
                        RULE_NAME,
                        "RECEIPT_DATE_IN_FUTURE",
                        "Receipt printed date " + printedDate + " is in the future (today=" + today + ")"
                );
            }

            LocalDate oldestAllowed = today.minusDays(properties.getMaxReceiptAgeDays());
            if (printedDate.isBefore(oldestAllowed)) {
                return ReceiptRuleResult.flag(
                        RULE_NAME,
                        "RECEIPT_TOO_OLD",
                        "Receipt printed date " + printedDate + " exceeds max age of "
                                + properties.getMaxReceiptAgeDays() + " days"
                );
            }
        }

        if (validUntilDate != null && validUntilDate.isBefore(today)) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "RECEIPT_EXPIRED",
                    "Receipt voucher expired on " + validUntilDate + " (today=" + today + ")"
            );
        }

        return ReceiptRuleResult.pass(RULE_NAME);
    }
}
