package com.kaucjuszGo.domain.receipt.rule;

import java.util.List;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

@Component
public class ItemsSumRule implements ReceiptRule {

    public static final String RULE_NAME = "ItemsSumRule";

    private final ReceiptScannerProperties properties;

    public ItemsSumRule(ReceiptScannerProperties properties) {
        this.properties = properties;
    }

    @Override
    public ReceiptRuleResult evaluate(RawReceiptExtraction extraction, ParsedReceipt parsed) {
        if (extraction == null || parsed == null || parsed.totalAmountGrosze() == null) {
            return ReceiptRuleResult.pass(RULE_NAME);
        }

        int receiptTotal = parsed.totalAmountGrosze();
        int maxAllowedDiff = properties.getMaxOcrAmountDiffGrosze();

        Integer summaryAmount = extraction.printedSummaryAmountGrosze();
        if (summaryAmount != null && Math.abs(summaryAmount - receiptTotal) > maxAllowedDiff) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "ITEMS_SUM_MISMATCH",
                    "Printed summary line " + summaryAmount + " gr differs from receipt total " + receiptTotal + " gr"
            );
        }

        List<ReceiptLineItem> items = extraction.items();
        if (items.isEmpty()) {
            return ReceiptRuleResult.pass(RULE_NAME);
        }

        int itemsSum = items.stream().mapToInt(ReceiptLineItem::totalAmountGrosze).sum();
        int itemsCount = items.stream().mapToInt(ReceiptLineItem::quantity).sum();
        int diff = itemsSum - receiptTotal;

        // Suma pozycji wyzsza niz kwota paragonu nie wynika z pominiecia wiersza przez OCR
        if (diff > maxAllowedDiff) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "ITEMS_SUM_MISMATCH",
                    "Parsed items sum " + itemsSum + " gr exceeds receipt total " + receiptTotal + " gr"
            );
        }

        // Suma nizsza flagujemy tylko wtedy, gdy liczba sztuk potwierdza, ze OCR odczytal komplet pozycji
        Integer printedCount = extraction.printedTotalItemsCount();
        if (printedCount != null && itemsCount == printedCount && Math.abs(diff) > maxAllowedDiff) {
            return ReceiptRuleResult.flag(
                    RULE_NAME,
                    "ITEMS_SUM_MISMATCH",
                    "Complete parsed items (" + itemsCount + " pcs) sum " + itemsSum
                            + " gr differs from receipt total " + receiptTotal + " gr"
            );
        }

        return ReceiptRuleResult.pass(RULE_NAME);
    }
}
