package com.kaucjuszGo.domain.receipt.ocr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.ocr.ReceiptItemParser.ParsedItemsResult;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem.ItemCategory;

class ReceiptItemParserTest {

    private final ReceiptItemParser parser = new ReceiptItemParser();

    @Test
    void shouldParseBiedronkaLineItems() {
        String text = """
                Biedronka
                PLN 41.50
                | 38x Puszka 19.00
                45x But. plastikowa 22.50
                Voucher niewykorzystany w okresie
                """;

        ParsedItemsResult result = parser.parse(text);

        assertEquals(2, result.items().size());
        assertEquals(ItemCategory.CAN, result.items().get(0).category());
        assertEquals(38, result.items().get(0).quantity());
        assertEquals(1900, result.items().get(0).totalAmountGrosze());
        assertTrue(result.items().get(0).deposit());

        assertEquals(ItemCategory.PET_BOTTLE, result.items().get(1).category());
        assertEquals(45, result.items().get(1).quantity());
        assertEquals(2250, result.items().get(1).totalAmountGrosze());
        assertNull(result.printedTotalItemsCount());
    }

    @Test
    void shouldParseItemsWithUnitPriceColumnOcrArtifactsAndSummaryLine() {
        String text = """
                Lewiatan 11205 Slawkow
                41-260 Slawkow
                29 x Puszka 0.50z! 14,50zt
                34 x Butelka plastikowa 0 17,00zt
                63 31,50zt
                Data waznosci kuponu: 2027-01-07
                """;

        ParsedItemsResult result = parser.parse(text);

        assertEquals(2, result.items().size());
        assertEquals(1450, result.items().get(0).totalAmountGrosze());
        assertEquals(1700, result.items().get(1).totalAmountGrosze());
        assertEquals(63, result.printedTotalItemsCount());
        assertEquals(3150, result.printedSummaryAmountGrosze());
    }

    @Test
    void shouldParseKauflandCratesAndValidateCrateUnitConsistency() {
        String text = """
                Kaufland
                1 x Skrzynka Kozel 8,00zł
                2 x Skrzynka Lech 16,00zł
                3 24,00zt
                """;

        ParsedItemsResult result = parser.parse(text);

        assertEquals(2, result.items().size());
        assertEquals(ItemCategory.CRATE, result.items().get(0).category());
        assertEquals(800, result.items().get(0).totalAmountGrosze());
        assertEquals(1600, result.items().get(1).totalAmountGrosze());
        assertTrue(result.items().stream().allMatch(ReceiptItemParser::isQuantityConsistentWithAmount));
        assertEquals(3, result.printedTotalItemsCount());
        assertEquals(2400, result.printedSummaryAmountGrosze());
    }

    @Test
    void shouldHandleLidlOcrNoiseAndDetectInconsistentQuantity() {
        String text = """
                ix But. bez kaucJi 0.10
                373% Butelka kaueJja 189. 50
                7% But. bez kauc Ji 0.70
                """;

        ParsedItemsResult result = parser.parse(text);

        assertEquals(3, result.items().size());
        assertEquals(1, result.items().get(0).quantity());
        assertFalse(result.items().get(0).deposit());
        assertEquals(10, result.items().get(0).totalAmountGrosze());
        assertTrue(ReceiptItemParser.isQuantityConsistentWithAmount(result.items().get(0)));

        assertEquals(373, result.items().get(1).quantity());
        assertEquals(18950, result.items().get(1).totalAmountGrosze());
        assertFalse(ReceiptItemParser.isQuantityConsistentWithAmount(result.items().get(1)));

        assertEquals(7, result.items().get(2).quantity());
        assertEquals(70, result.items().get(2).totalAmountGrosze());
        assertTrue(ReceiptItemParser.isQuantityConsistentWithAmount(result.items().get(2)));
    }

    @Test
    void shouldRejectTruncatedOrCorruptedLinesWhileKeepingZeroNonDeposit() {
        String text = """
                50 x Puszka 0.50
                6x Puszka n.kaucyina 0.06
                6x Puszka n.kaucyjna 0.00
                x Sxizynka Kozel 68,0021
                14:28:02 20-PAZ-2026
                """;

        ParsedItemsResult result = parser.parse(text);

        assertEquals(1, result.items().size());
        assertEquals(6, result.items().get(0).quantity());
        assertEquals(0, result.items().get(0).totalAmountGrosze());
        assertFalse(result.items().get(0).deposit());
        assertNull(result.printedTotalItemsCount());
    }
}
