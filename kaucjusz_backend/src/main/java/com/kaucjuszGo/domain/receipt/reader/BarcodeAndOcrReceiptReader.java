package com.kaucjuszGo.domain.receipt.reader;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper.AlignedBarcodeCrop;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper.PreparedOcrRegion;
import com.kaucjuszGo.domain.receipt.ocr.OcrAmountParser;
import com.kaucjuszGo.domain.receipt.ocr.OcrEngine;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptMetadataExtractor;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptMetadataExtractor.ExtractedReceiptMetadata;

@Component
@Primary
public class BarcodeAndOcrReceiptReader implements ReceiptReader {

    private static final Logger log = LoggerFactory.getLogger(BarcodeAndOcrReceiptReader.class);

    private final BarcodeOnlyReceiptReader barcodeReader;
    private final AmountRegionCropper amountRegionCropper;
    private final OcrEngine ocrEngine;
    private final OcrAmountParser ocrAmountParser;
    private final ReceiptMetadataExtractor metadataExtractor;
    private final ReceiptScannerProperties properties;

    public BarcodeAndOcrReceiptReader(
            BarcodeOnlyReceiptReader barcodeReader,
            AmountRegionCropper amountRegionCropper,
            OcrEngine ocrEngine,
            OcrAmountParser ocrAmountParser,
            ReceiptScannerProperties properties
    ) {
        this(barcodeReader, amountRegionCropper, ocrEngine, ocrAmountParser, new ReceiptMetadataExtractor(), properties);
    }

    @Autowired
    public BarcodeAndOcrReceiptReader(
            BarcodeOnlyReceiptReader barcodeReader,
            AmountRegionCropper amountRegionCropper,
            OcrEngine ocrEngine,
            OcrAmountParser ocrAmountParser,
            ReceiptMetadataExtractor metadataExtractor,
            ReceiptScannerProperties properties
    ) {
        this.barcodeReader = barcodeReader;
        this.amountRegionCropper = amountRegionCropper;
        this.ocrEngine = ocrEngine;
        this.ocrAmountParser = ocrAmountParser;
        this.metadataExtractor = metadataExtractor;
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
            AlignedBarcodeCrop alignedCrop = amountRegionCropper.locateAndCropAboveBarcode(
                    image,
                    barcodeResult.barcodeBounds()
            );
            if (alignedCrop == null) {
                return barcodeResult;
            }

            PreparedOcrRegion prepared = amountRegionCropper.prepareRegionForOcr(alignedCrop.rawCrop());
            String rawOcrText = null;
            Integer ocrAmountGrosze = null;
            if (prepared != null) {
                Optional<String> bannerText = ocrEngine.recognizeText(prepared.image());
                if (bannerText.isPresent()) {
                    rawOcrText = bannerText.get();
                    ocrAmountGrosze = ocrAmountParser.parseAmountGrosze(rawOcrText).orElse(null);
                }
            }

            String fullReceiptOcrText = null;
            ExtractedReceiptMetadata metadata = ExtractedReceiptMetadata.empty();
            if (properties.isFullReceiptOcrEnabled()) {
                BufferedImage receiptStrip = amountRegionCropper.cropFullReceiptStrip(alignedCrop);
                if (receiptStrip != null) {
                    Optional<String> fullText = ocrEngine.recognizeFullText(receiptStrip);
                    if (fullText.isPresent()) {
                        fullReceiptOcrText = fullText.get();
                        metadata = metadataExtractor.extract(fullReceiptOcrText);
                    }
                }
            }

            return new RawReceiptExtraction(
                    barcodeResult.rawBarcode(),
                    barcodeResult.barcodeFormat(),
                    barcodeResult.barcodeBounds(),
                    ocrAmountGrosze,
                    rawOcrText,
                    fullReceiptOcrText,
                    metadata.detectedOperator(),
                    metadata.printedDate(),
                    metadata.validUntilDate(),
                    metadata.machineId(),
                    metadata.storeId(),
                    metadata.voucherNumber()
            );
        } catch (Exception e) {
            log.warn("OCR extraction failed, falling back to barcode-only result", e);
            return barcodeResult;
        }
    }
}
