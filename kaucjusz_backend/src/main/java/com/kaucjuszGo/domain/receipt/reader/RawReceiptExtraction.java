package com.kaucjuszGo.domain.receipt.reader;

import java.time.LocalDate;

import com.kaucjuszGo.domain.receipt.RetailOperator;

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
        String voucherNumber
) {
    public RawReceiptExtraction(String rawBarcode, String barcodeFormat) {
        this(rawBarcode, barcodeFormat, null, null, null, null, null, null, null, null, null, null);
    }

    public RawReceiptExtraction(
            String rawBarcode,
            String barcodeFormat,
            BarcodeBounds barcodeBounds,
            Integer ocrAmountGrosze,
            String rawOcrText
    ) {
        this(rawBarcode, barcodeFormat, barcodeBounds, ocrAmountGrosze, rawOcrText,
                null, null, null, null, null, null, null);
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
}
