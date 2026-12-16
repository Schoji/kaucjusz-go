package com.kaucjuszGo.domain.receipt.reader;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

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
import com.kaucjuszGo.domain.receipt.ocr.ReceiptItemParser;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptItemParser.ParsedItemsResult;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptMetadataExtractor;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptMetadataExtractor.ExtractedReceiptMetadata;

@Component
@Primary
public class BarcodeAndOcrReceiptReader implements ReceiptReader {

    private static final Logger log = LoggerFactory.getLogger(BarcodeAndOcrReceiptReader.class);
    // Wirtualne watki (Java 21) nie blokuja ForkJoinPool.commonPool podczas czekania na proces Tesseract
    private static final ExecutorService OCR_EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

    private final BarcodeOnlyReceiptReader barcodeReader;
    private final AmountRegionCropper amountRegionCropper;
    private final OcrEngine ocrEngine;
    private final OcrAmountParser ocrAmountParser;
    private final ReceiptMetadataExtractor metadataExtractor;
    private final ReceiptItemParser itemParser;
    private final ReceiptScannerProperties properties;

    public BarcodeAndOcrReceiptReader(
            BarcodeOnlyReceiptReader barcodeReader,
            AmountRegionCropper amountRegionCropper,
            OcrEngine ocrEngine,
            OcrAmountParser ocrAmountParser,
            ReceiptScannerProperties properties
    ) {
        this(barcodeReader, amountRegionCropper, ocrEngine, ocrAmountParser,
                new ReceiptMetadataExtractor(), new ReceiptItemParser(), properties);
    }

    public BarcodeAndOcrReceiptReader(
            BarcodeOnlyReceiptReader barcodeReader,
            AmountRegionCropper amountRegionCropper,
            OcrEngine ocrEngine,
            OcrAmountParser ocrAmountParser,
            ReceiptMetadataExtractor metadataExtractor,
            ReceiptScannerProperties properties
    ) {
        this(barcodeReader, amountRegionCropper, ocrEngine, ocrAmountParser,
                metadataExtractor, new ReceiptItemParser(), properties);
    }

    @Autowired
    public BarcodeAndOcrReceiptReader(
            BarcodeOnlyReceiptReader barcodeReader,
            AmountRegionCropper amountRegionCropper,
            OcrEngine ocrEngine,
            OcrAmountParser ocrAmountParser,
            ReceiptMetadataExtractor metadataExtractor,
            ReceiptItemParser itemParser,
            ReceiptScannerProperties properties
    ) {
        this.barcodeReader = barcodeReader;
        this.amountRegionCropper = amountRegionCropper;
        this.ocrEngine = ocrEngine;
        this.ocrAmountParser = ocrAmountParser;
        this.metadataExtractor = metadataExtractor;
        this.itemParser = itemParser;
        this.properties = properties;
    }

    @Override
    public RawReceiptExtraction extract(InputStream imageStream) {
        if (imageStream == null) {
            return new RawReceiptExtraction(null, null);
        }

        final BufferedImage image;
        try {
            image = ImageIO.read(imageStream);
        } catch (IOException e) {
            log.warn("Failed to read receipt image stream", e);
            return new RawReceiptExtraction(null, null);
        }

        if (image == null) {
            log.warn("Uploaded file is not a supported image format");
            return new RawReceiptExtraction(null, null);
        }

        RawReceiptExtraction barcodeResult = barcodeReader.extract(image);

        if (!properties.isOcrEnabled()
                || !barcodeResult.hasBarcode()
                || barcodeResult.barcodeBounds() == null) {
            return barcodeResult;
        }

        try {
            AlignedBarcodeCrop alignedCrop = amountRegionCropper.locateAndCropAboveBarcode(
                    image,
                    barcodeResult.barcodeBounds()
            );
            if (alignedCrop == null) {
                return barcodeResult;
            }

            Optional<String> bannerText;
            Optional<String> fullText = Optional.empty();

            if (properties.isFullReceiptOcrEnabled()) {
                CompletableFuture<Optional<String>> bannerFuture = CompletableFuture.supplyAsync(
                        () -> recognizeBannerText(alignedCrop),
                        OCR_EXECUTOR
                );
                try {
                    fullText = recognizeFullReceiptText(alignedCrop);
                    bannerText = bannerFuture.join();
                } catch (RuntimeException e) {
                    bannerFuture.cancel(true);
                    throw e;
                }
            } else {
                bannerText = recognizeBannerText(alignedCrop);
            }

            String rawOcrText = bannerText.orElse(null);
            Integer ocrAmountGrosze = bannerText
                    .flatMap(ocrAmountParser::parseAmountGrosze)
                    .orElse(null);

            String fullReceiptOcrText = fullText.orElse(null);
            ExtractedReceiptMetadata metadata = fullText
                    .map(metadataExtractor::extract)
                    .orElseGet(ExtractedReceiptMetadata::empty);
            ParsedItemsResult parsedItems = fullText
                    .map(itemParser::parse)
                    .orElseGet(ParsedItemsResult::empty);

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
                    metadata.voucherNumber(),
                    parsedItems.items(),
                    parsedItems.printedTotalItemsCount(),
                    parsedItems.printedSummaryAmountGrosze()
            );
        } catch (Exception e) {
            log.warn("OCR extraction failed, falling back to barcode-only result", e);
            return barcodeResult;
        }
    }

    private Optional<String> recognizeBannerText(AlignedBarcodeCrop alignedCrop) {
        try {
            PreparedOcrRegion prepared = amountRegionCropper.prepareRegionForOcr(alignedCrop.rawCrop());
            return prepared == null ? Optional.empty() : ocrEngine.recognizeText(prepared.image());
        } catch (Exception e) {
            log.warn("Banner OCR failed", e);
            return Optional.empty();
        }
    }

    private Optional<String> recognizeFullReceiptText(AlignedBarcodeCrop alignedCrop) {
        try {
            BufferedImage receiptStrip = amountRegionCropper.cropFullReceiptStrip(alignedCrop);
            return receiptStrip == null ? Optional.empty() : ocrEngine.recognizeFullText(receiptStrip);
        } catch (Exception e) {
            log.warn("Full-receipt OCR failed", e);
            return Optional.empty();
        }
    }
}
