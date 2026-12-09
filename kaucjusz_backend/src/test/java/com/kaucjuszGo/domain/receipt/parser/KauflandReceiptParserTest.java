package com.kaucjuszGo.domain.receipt.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

class KauflandReceiptParserTest {

    private final KauflandReceiptParser parser = new KauflandReceiptParser();

    @Test
    void shouldSupportKauflandBarcode() {
        assertTrue(parser.supports(new RawReceiptExtraction("9670484904184040068001027286", "CODE_128")));
        assertFalse(parser.supports(new RawReceiptExtraction("201000702189501691150423", "CODE_128")));
    }

    @Test
    void shouldAcceptKauflandWhenOcrProvidesAmount() {
        var extraction = new RawReceiptExtraction(
                "9670484904184040068001027286",
                "CODE_128",
                null,
                2400,
                "24,00zl"
        );

        ParsedReceipt result = parser.parse(extraction);

        assertEquals(RetailOperator.KAUFLAND, result.operator());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, result.status());
        assertEquals(2400, result.depositAmountGrosze());
        assertEquals(0, result.nonDepositAmountGrosze());
        assertEquals(2400, result.totalAmountGrosze());
    }

    @Test
    void shouldSendToVerificationWhenOcrAmountIsMissing() {
        var extraction = new RawReceiptExtraction("9670484904184040068001027286", "CODE_128");

        ParsedReceipt result = parser.parse(extraction);

        assertEquals(RetailOperator.KAUFLAND, result.operator());
        assertEquals(ReceiptScanStatus.DO_WERYFIKACJI, result.status());
        assertNull(result.depositAmountGrosze());
    }
}
