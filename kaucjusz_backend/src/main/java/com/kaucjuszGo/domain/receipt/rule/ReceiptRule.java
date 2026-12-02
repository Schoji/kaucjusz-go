package com.kaucjuszGo.domain.receipt.rule;

import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

public interface ReceiptRule {

    ReceiptRuleResult evaluate(RawReceiptExtraction extraction, ParsedReceipt parsed);
}
