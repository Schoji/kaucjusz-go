package com.kaucjuszGo.domain.receipt.reader;

public record RawReceiptExtraction(
        String rawBarcode,
        String barcodeFormat,
        BarcodeBounds barcodeBounds,
        Integer ocrAmountGrosze,
        String rawOcrText
) {
    public RawReceiptExtraction(String rawBarcode, String barcodeFormat) {
        this(rawBarcode, barcodeFormat, null, null, null);
    }

    public boolean hasBarcode() {
        return rawBarcode != null && !rawBarcode.isBlank();
    }

    public boolean hasOcrAmount() {
        return ocrAmountGrosze != null;
    }
}
