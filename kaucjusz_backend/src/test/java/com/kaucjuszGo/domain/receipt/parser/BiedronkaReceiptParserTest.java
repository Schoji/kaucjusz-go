package com.kaucjuszGo.domain.receipt.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

class BiedronkaReceiptParserTest {

    private final BiedronkaReceiptParser parser = new BiedronkaReceiptParser();

    @Test
    void shouldSupportValidBiedronkaBarcode() {
        var extraction = new RawReceiptExtraction("9866090138461179239714703859", "CODE_128");
        assertTrue(parser.supports(extraction));
    }

    @Test
    void shouldNotSupportOtherOperatorBarcode() {
        var extraction = new RawReceiptExtraction("201000702189501691150423", "CODE_128");
        assertFalse(parser.supports(extraction));
    }

    @Test
    void shouldParseDepositAmountFromBiedronkaBarcode() {
        var extraction = new RawReceiptExtraction("9866090138461179239714703859", "CODE_128");

        ParsedReceipt result = parser.parse(extraction);

        assertEquals(RetailOperator.BIEDRONKA, result.operator());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, result.status());
        assertEquals(3850, result.depositAmountGrosze());
        assertEquals(0, result.nonDepositAmountGrosze());
        assertEquals(3850, result.totalAmountGrosze());
    }

    @Test
    void shouldParseSecondRealBiedronkaBarcode() {
        var extraction = new RawReceiptExtraction("9866109025441179223250902706", "CODE_128");

        ParsedReceipt result = parser.parse(extraction);

        assertEquals(RetailOperator.BIEDRONKA, result.operator());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, result.status());
        assertEquals(2700, result.depositAmountGrosze());
    }

    @Test
    void shouldRejectReceiptWithZeroDepositAmount() {
        var extraction = new RawReceiptExtraction("9866090138461179239714700009", "CODE_128");

        ParsedReceipt result = parser.parse(extraction);

        assertEquals(RetailOperator.BIEDRONKA, result.operator());
        assertEquals(ReceiptScanStatus.ODRZUCONY, result.status());
        assertEquals(0, result.depositAmountGrosze());
    }

    @Test
    void shouldSupportAndParseNewRecyklomatFormat984() {
        var extraction18 = new RawReceiptExtraction("9841206925861179284504101805", "CODE_128");
        var extraction5150 = new RawReceiptExtraction("9840893215691179205210905156", "CODE_128");

        assertTrue(parser.supports(extraction18));
        assertTrue(parser.supports(extraction5150));

        ParsedReceipt res18 = parser.parse(extraction18);
        assertEquals(RetailOperator.BIEDRONKA, res18.operator());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, res18.status());
        assertEquals(1800, res18.depositAmountGrosze());

        ParsedReceipt res5150 = parser.parse(extraction5150);
        assertEquals(RetailOperator.BIEDRONKA, res5150.operator());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, res5150.status());
        assertEquals(5150, res5150.depositAmountGrosze());
    }

    @Test
    void shouldSupportAndParseNewRecyklomatFormat934() {
        var extraction = new RawReceiptExtraction("9341405450681179285031508159", "CODE_128");

        assertTrue(parser.supports(extraction));

        ParsedReceipt result = parser.parse(extraction);
        assertEquals(RetailOperator.BIEDRONKA, result.operator());
        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, result.status());
        assertEquals(8150, result.depositAmountGrosze());
    }

    @Test
    void shouldSendToVerificationWhenFixedBlock1179IsMissing() {
        var extraction = new RawReceiptExtraction("9841206925860000284504101805", "CODE_128");

        assertTrue(parser.supports(extraction));

        ParsedReceipt result = parser.parse(extraction);
        assertEquals(RetailOperator.BIEDRONKA, result.operator());
        assertEquals(ReceiptScanStatus.DO_WERYFIKACJI, result.status());
        assertNull(result.depositAmountGrosze());
    }
}
