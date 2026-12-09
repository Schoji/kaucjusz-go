package com.kaucjuszGo.domain.receipt.reader;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper.PreparedOcrRegion;
import com.kaucjuszGo.domain.receipt.ocr.OcrAmountParser;
import com.kaucjuszGo.domain.receipt.ocr.OcrEngine;

@Component
@Primary
public class BarcodeAndOcrReceiptReader implements ReceiptReader {

    private static final Logger log = LoggerFactory.getLogger(BarcodeAndOcrReceiptReader.class);

    private final BarcodeOnlyReceiptReader barcodeReader;
    private final AmountRegionCropper amountRegionCropper;
    private final OcrEngine ocrEngine;
    private final OcrAmountParser ocrAmountParser;
    private final ReceiptScannerProperties properties;

    public BarcodeAndOcrReceiptReader(
            BarcodeOnlyReceiptReader barcodeReader,
            AmountRegionCropper amountRegionCropper,
            OcrEngine ocrEngine,
            OcrAmountParser ocrAmountParser,
            ReceiptScannerProperties properties
    ) {
        this.barcodeReader = barcodeReader;
        this.amountRegionCropper = amountRegionCropper;
        this.ocrEngine = ocrEngine;
        this.ocrAmountParser = ocrAmountParser;
        this.properties = properties;
    }

    @Override
    public RawReceiptExtraction extract(InputStream imageStream) {
        if (imageStream == null) {
            return new RawReceiptExtraction(null, null);
        }

        final byte[] imageBytes;
        try {
            imageBytes = imageStream.readAllBytes();
        } catch (IOException e) {
            log.warn("Failed to read receipt image bytes", e);
            return new RawReceiptExtraction(null, null);
        }

        RawReceiptExtraction barcodeResult = barcodeReader.extract(new ByteArrayInputStream(imageBytes));

        if (!properties.isOcrEnabled()
                || !barcodeResult.hasBarcode()
                || barcodeResult.barcodeBounds() == null) {
            return barcodeResult;
        }

        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(imageBytes));
            PreparedOcrRegion prepared = amountRegionCropper.cropAndPrepareAboveBarcode(
                    image,
                    barcodeResult.barcodeBounds()
            );
            if (prepared == null) {
                return barcodeResult;
            }

            Optional<String> rawOcrText = ocrEngine.recognizeText(prepared.image());
            if (rawOcrText.isEmpty()) {
                return barcodeResult;
            }

            Integer ocrAmountGrosze = ocrAmountParser.parseAmountGrosze(rawOcrText.get()).orElse(null);
            return new RawReceiptExtraction(
                    barcodeResult.rawBarcode(),
                    barcodeResult.barcodeFormat(),
                    barcodeResult.barcodeBounds(),
                    ocrAmountGrosze,
                    rawOcrText.get()
            );
        } catch (Exception e) {
            log.warn("OCR extraction failed, falling back to barcode-only result", e);
            return barcodeResult;
        }
    }
}
