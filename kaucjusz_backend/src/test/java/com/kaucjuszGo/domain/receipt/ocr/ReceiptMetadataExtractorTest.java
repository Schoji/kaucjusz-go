package com.kaucjuszGo.domain.receipt.ocr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptMetadataExtractor.ExtractedReceiptMetadata;

class ReceiptMetadataExtractorTest {

    private final ReceiptMetadataExtractor extractor = new ReceiptMetadataExtractor();

    @Test
    void shouldExtractLidlMetadataWithPolishMonthMachineAndSerial() {
        String text = """
                Lidl sp. z o.o sp.k.
                ul. Poznanska 48, 62-080 Jankowice, Tarnowo Podgorne
                NIP: 7811897358
                Kupon jest wazny 100 dni
                Tomra 9
                606657-90360000-14081-00
                14:28:02 20-PAZ-2026
                """;

        ExtractedReceiptMetadata meta = extractor.extract(text);

        assertEquals(RetailOperator.LIDL, meta.detectedOperator());
        assertEquals(LocalDate.of(2026, 10, 20), meta.printedDate());
        assertNull(meta.validUntilDate());
        assertEquals("TOMRA-9", meta.machineId());
        assertEquals("606657-90360000-14081-00", meta.voucherNumber());
    }

    @Test
    void shouldExtractBiedronkaRecyklomatPrintAndExpiryDates() {
        String text = """
                Biedronka
                Jeronimo Martins Polska S.A.
                DATA WYDRUKU: 2026-10-24 13:30
                Suma:18,00zl
                Do wykorzystania do dnia:
                2027-02-21
                """;

        ExtractedReceiptMetadata meta = extractor.extract(text);

        assertEquals(RetailOperator.BIEDRONKA, meta.detectedOperator());
        assertEquals(LocalDate.of(2026, 10, 24), meta.printedDate());
        assertEquals(LocalDate.of(2027, 2, 21), meta.validUntilDate());
    }

    @Test
    void shouldExtractKauflandDateBonNumberAndRvmMachineId() {
        String text = """
                Kaufland Polska Markety
                NIP: 8992367273
                Bon 28380
                24,00zl
                RVM Systems
                20252107496
                pt., 23.10.2026 - 16:29:06
                """;

        ExtractedReceiptMetadata meta = extractor.extract(text);

        assertEquals(RetailOperator.KAUFLAND, meta.detectedOperator());
        assertEquals(LocalDate.of(2026, 10, 23), meta.printedDate());
        assertEquals("RVM-20252107496", meta.machineId());
        assertEquals("28380", meta.voucherNumber());
    }

    @Test
    void shouldExtractDinoOperatorAndReturnNullOnBlankText() {
        ExtractedReceiptMetadata dino = extractor.extract("DINO POLSKA UL. OSTROWSKA 122, 63-700 KROTOSZYN");
        assertEquals(RetailOperator.DINO, dino.detectedOperator());

        ExtractedReceiptMetadata empty = extractor.extract("   ");
        assertNull(empty.detectedOperator());
        assertNull(empty.printedDate());
    }

    @Test
    void shouldHandleMinorOcrNoiseInLidlPolishDateAndTomraName() {
        ExtractedReceiptMetadata spacedYear = extractor.extract("Tonra 9\n14802127 27? -PAZ-20 26");
        assertEquals(LocalDate.of(2026, 10, 27), spacedYear.printedDate());
        assertEquals("TOMRA-9", spacedYear.machineId());

        ExtractedReceiptMetadata missingSecondDash = extractor.extract("Lidl sp. z o.o.\n03-PAz2026");
        assertEquals(LocalDate.of(2026, 10, 3), missingSecondDash.printedDate());
    }
}
