package com.kaucjuszGo.domain.receipt.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

class LewiatanReceiptParserTest {

    private final LewiatanReceiptParser parser = new LewiatanReceiptParser();

    @Test
    void shouldSupportRealLewiatanBarcode() {
        var extraction = new RawReceiptExtraction("34112057802610090758931509", "CODE_128");
        assertTrue(parser.supports(extraction));
    }

    @Test
    void shouldNotSupportOtherLengthOrInvalidDate() {
        assertFalse(parser.supports(new RawReceiptExtraction("201000702189501691150423", "CODE_128")));
        assertFalse(parser.supports(new RawReceiptExtraction("34112057802602300758931509", "CODE_128")));
        assertFalse(parser.supports(new RawReceiptExtraction("34112057809999990758931509", "CODE_128")));
    }

    @Test
    void shouldParseDepositAmountFromRealLewiatanBarcode() {
        var extraction = new RawReceiptExtraction("34112057802610090758931509", "CODE_128");

        ParsedReceipt result = parser.parse(extraction);

        assertEquals(RetailOperator.LEWIATAN, result.operator());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, result.status());
        assertEquals(3150, result.depositAmountGrosze());
        assertEquals(0, result.nonDepositAmountGrosze());
        assertEquals(3150, result.totalAmountGrosze());
        assertEquals("11205", result.storeId());
        assertEquals(LocalDate.of(2026, 10, 9), result.printedDate());
    }

    @Test
    void shouldRejectReceiptWithZeroDepositAmount() {
        var extraction = new RawReceiptExtraction("34112057802610090758900009", "CODE_128");

        ParsedReceipt result = parser.parse(extraction);

        assertEquals(RetailOperator.LEWIATAN, result.operator());
        assertEquals(ReceiptScanStatus.ODRZUCONY, result.status());
        assertEquals(0, result.depositAmountGrosze());
    }
}
