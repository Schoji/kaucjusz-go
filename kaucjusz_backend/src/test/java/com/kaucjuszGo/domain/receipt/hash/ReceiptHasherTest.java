package com.kaucjuszGo.domain.receipt.hash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.hash.ReceiptHasher.DualHashResult;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem.ItemCategory;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;

class ReceiptHasherTest {

    private final ReceiptHasher hasher = new ReceiptHasher();

    @Test
    void shouldComputeDeterministicDualHashesForLidlReceipt() {
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL,
                ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000702189501691150423",
                18950,
                70,
                19020
        );

        DualHashResult first = hasher.computeHashes(parsed);
        DualHashResult second = hasher.computeHashes(parsed);

        assertNotNull(first.barcodeHash());
        assertNotNull(first.receiptFingerprintHash());
        assertEquals(64, first.barcodeHash().length());
        assertEquals(64, first.receiptFingerprintHash().length());
        assertEquals(first.barcodeHash(), second.barcodeHash());
        assertEquals(first.receiptFingerprintHash(), second.receiptFingerprintHash());
        assertEquals(
                "LIDL|201000702189501691150423|18950|70|19020|NULL|NULL|NULL|NULL|NULL|NULL|NULL",
                first.canonicalPayload()
        );
    }

    @Test
    void shouldNormalizeWhitespaceInBarcode() {
        var clean = new ParsedReceipt(
                RetailOperator.LIDL,
                ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000702189501691150423",
                18950,
                70,
                19020
        );
        var withSpaces = new ParsedReceipt(
                RetailOperator.LIDL,
                ReceiptScanStatus.ZAAKCEPTOWANY,
                " 2010 00702189501691150423 ",
                18950,
                70,
                19020
        );

        DualHashResult cleanResult = hasher.computeHashes(clean);
        DualHashResult spacedResult = hasher.computeHashes(withSpaces);

        assertEquals(cleanResult.barcodeHash(), spacedResult.barcodeHash());
        assertEquals(cleanResult.receiptFingerprintHash(), spacedResult.receiptFingerprintHash());
    }

    @Test
    void shouldProduceDifferentFingerprintWhenAmountChanges() {
        var original = new ParsedReceipt(
                RetailOperator.LIDL,
                ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000702189501691150423",
                18950,
                70,
                19020
        );
        var tampered = new ParsedReceipt(
                RetailOperator.LIDL,
                ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000702189501691150423",
                20000,
                70,
                20070
        );

        DualHashResult originalResult = hasher.computeHashes(original);
        DualHashResult tamperedResult = hasher.computeHashes(tampered);

        assertEquals(originalResult.barcodeHash(), tamperedResult.barcodeHash());
        assertNotEquals(originalResult.receiptFingerprintHash(), tamperedResult.receiptFingerprintHash());
    }

    @Test
    void shouldComputeHashesForFallbackReceiptWithBarcodeOnly() {
        var kaufland = new ParsedReceipt(
                RetailOperator.KAUFLAND,
                ReceiptScanStatus.DO_WERYFIKACJI,
                "9670484904184040068001027286",
                null,
                null,
                null
        );

        DualHashResult result = hasher.computeHashes(kaufland);

        assertNotNull(result.barcodeHash());
        assertNotNull(result.receiptFingerprintHash());
        assertEquals(
                "KAUFLAND|9670484904184040068001027286|NULL|NULL|NULL|NULL|NULL|NULL|NULL|NULL|NULL|NULL",
                result.canonicalPayload()
        );
    }

    @Test
    void shouldReturnNullHashesWhenNoIdentifiableDataPresent() {
        var unreadable = new ParsedReceipt(
                RetailOperator.UNKNOWN,
                ReceiptScanStatus.DO_WERYFIKACJI,
                null,
                null,
                null,
                null
        );

        DualHashResult result = hasher.computeHashes(unreadable);

        assertNull(result.barcodeHash());
        assertNull(result.receiptFingerprintHash());
    }

    @Test
    void shouldIncludeV2MetadataInCanonicalFingerprintPayload() {
        var withMeta = new ParsedReceipt(
                RetailOperator.LIDL,
                ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000702189501691150423",
                18950,
                70,
                19020,
                LocalDate.of(2026, 10, 20),
                null,
                "TOMRA-9",
                null,
                "606657-90360000-14081-00"
        );
        var withoutMeta = new ParsedReceipt(
                RetailOperator.LIDL,
                ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000702189501691150423",
                18950,
                70,
                19020
        );

        DualHashResult metaResult = hasher.computeHashes(withMeta);
        DualHashResult plainResult = hasher.computeHashes(withoutMeta);

        assertEquals(plainResult.barcodeHash(), metaResult.barcodeHash());
        assertNotEquals(plainResult.receiptFingerprintHash(), metaResult.receiptFingerprintHash());
        assertEquals(
                "LIDL|201000702189501691150423|18950|70|19020|NULL|NULL|2026-10-20|NULL|TOMRA-9|NULL|606657-90360000-14081-00",
                metaResult.canonicalPayload()
        );
    }

    @Test
    void shouldIncludeTotalItemsCountAndOrderIndependentCanonicalItemsInPayload() {
        var first = new ParsedReceipt(
                RetailOperator.BIEDRONKA, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9866090138461179239779204155", 4150, 0, 4150
        ).withItems(List.of(
                new ReceiptLineItem(ItemCategory.PET_BOTTLE, "BUT. PLASTIKOWA", 45, 2250, true),
                new ReceiptLineItem(ItemCategory.CAN, "PUSZKA ALU", 38, 1900, true)
        ), 83);
        var reorderedWithTypoLabel = new ParsedReceipt(
                RetailOperator.BIEDRONKA, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9866090138461179239779204155", 4150, 0, 4150
        ).withItems(List.of(
                new ReceiptLineItem(ItemCategory.CAN, "PUSZKA ALL", 38, 1900, true),
                new ReceiptLineItem(ItemCategory.PET_BOTTLE, "BULELKA PLAST", 45, 2250, true)
        ), 83);

        DualHashResult h1 = hasher.computeHashes(first);
        DualHashResult h2 = hasher.computeHashes(reorderedWithTypoLabel);

        assertEquals(h1.canonicalPayload(), h2.canonicalPayload());
        assertEquals(h1.receiptFingerprintHash(), h2.receiptFingerprintHash());
        assertEquals(
                "BIEDRONKA|9866090138461179239779204155|4150|0|4150|83|CAN_DEP:38:1900,PET_BOTTLE_DEP:45:2250|NULL|NULL|NULL|NULL|NULL",
                h1.canonicalPayload()
        );
    }
}
