package com.kaucjuszGo.domain.receipt.ocr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class OcrAmountParserTest {

    private final OcrAmountParser parser = new OcrAmountParser();

    @Test
    void shouldParseAllPolishRetailerBannerFormats() {
        assertEquals(Optional.of(19020), parser.parseAmountGrosze("PLN 190.20"));
        assertEquals(Optional.of(1150), parser.parseAmountGrosze("PLN11.50"));
        assertEquals(Optional.of(1800), parser.parseAmountGrosze("Suma:18,00zł"));
        assertEquals(Optional.of(5150), parser.parseAmountGrosze("Suma: 51,50 zł"));
        assertEquals(Optional.of(2400), parser.parseAmountGrosze("24,00zł"));
        assertEquals(Optional.of(3150), parser.parseAmountGrosze("63      31,50zł"));
    }

    @Test
    void shouldFixCommonOcrLetterZeroMistakes() {
        assertEquals(Optional.of(5020), parser.parseAmountGrosze("PLN 5O.2O"));
        assertEquals(Optional.of(10), parser.parseAmountGrosze("PLN O.10"));
    }

    @Test
    void shouldIgnoreDatesAndBlankText() {
        assertTrue(parser.parseAmountGrosze("pt., 09.10.2026 - 13:57:20").isEmpty());
        assertTrue(parser.parseAmountGrosze("2027-01-07").isEmpty());
        assertTrue(parser.parseAmountGrosze("   ").isEmpty());
        assertTrue(parser.parseAmountGrosze(null).isEmpty());
    }
}
