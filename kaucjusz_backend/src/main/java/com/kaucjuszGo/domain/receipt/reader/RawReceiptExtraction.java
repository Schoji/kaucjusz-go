package com.kaucjuszGo.domain.receipt.reader;

import java.time.LocalDate;
import java.util.List;

import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem;

public record RawReceiptExtraction(
        String rawBarcode,
        String barcodeFormat,
        BarcodeBounds barcodeBounds,
        Integer ocrAmountGrosze,
        String rawOcrText,
        String fullReceiptOcrText,
        RetailOperator ocrDetectedOperator,
        LocalDate printedDate,
        LocalDate validUntilDate,
        String machineId,
        String storeId,
        String voucherNumber,
        List<ReceiptLineItem> items,
        Integer printedTotalItemsCount,
        Integer printedSummaryAmountGrosze
) {
    public RawReceiptExtraction {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public RawReceiptExtraction(String rawBarcode, String barcodeFormat) {
        this(rawBarcode, barcodeFormat, null, null, null, null, null, null, null, null, null, null,
                List.of(), null, null);
    }

    public RawReceiptExtraction(
            String rawBarcode,
            String barcodeFormat,
            BarcodeBounds barcodeBounds,
            Integer ocrAmountGrosze,
            String rawOcrText
    ) {
        this(rawBarcode, barcodeFormat, barcodeBounds, ocrAmountGrosze, rawOcrText,
                null, null, null, null, null, null, null, List.of(), null, null);
    }

    public RawReceiptExtraction(
            String rawBarcode,
            String barcodeFormat,
            BarcodeBounds barcodeBounds,
            Integer ocrAmountGrosze,
            String rawOcrText,
            String fullReceiptOcrText,
            RetailOperator ocrDetectedOperator,
            LocalDate printedDate,
            LocalDate validUntilDate,
            String machineId,
            String storeId,
            String voucherNumber
    ) {
        this(rawBarcode, barcodeFormat, barcodeBounds, ocrAmountGrosze, rawOcrText,
                fullReceiptOcrText, ocrDetectedOperator, printedDate, validUntilDate,
                machineId, storeId, voucherNumber, List.of(), null, null);
    }

    public boolean hasBarcode() {
        return rawBarcode != null && !rawBarcode.isBlank();
    }

    public boolean hasOcrAmount() {
        return ocrAmountGrosze != null;
    }

    public boolean hasFullReceiptOcrText() {
        return fullReceiptOcrText != null && !fullReceiptOcrText.isBlank();
    }

    public boolean hasItems() {
        return !items.isEmpty();
    }

    public int itemsSumGrosze() {
        return items.stream().mapToInt(ReceiptLineItem::totalAmountGrosze).sum();
    }
}
