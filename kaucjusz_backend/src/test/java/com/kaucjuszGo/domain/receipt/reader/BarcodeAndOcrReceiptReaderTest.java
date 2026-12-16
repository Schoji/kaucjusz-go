package com.kaucjuszGo.domain.receipt.reader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;
import com.kaucjuszGo.domain.receipt.ocr.AmountRegionCropper;
import com.kaucjuszGo.domain.receipt.ocr.OcrAmountParser;
import com.kaucjuszGo.domain.receipt.ocr.OcrEngine;

class BarcodeAndOcrReceiptReaderTest {

    @Test
    void shouldCombineBarcodeAndOcrAmountWhenOcrEnabled() throws Exception {
        ReceiptScannerProperties props = new ReceiptScannerProperties();
        props.setOcrEnabled(true);

        OcrEngine stubEngine = image -> Optional.of("PLN 24.00");
        BarcodeAndOcrReceiptReader reader = new BarcodeAndOcrReceiptReader(
                new BarcodeOnlyReceiptReader(),
                new AmountRegionCropper(),
                stubEngine,
                new OcrAmountParser(),
                props
        );

        byte[] receiptPng = createSyntheticReceiptPng("9670484904184040068001027286", "24,00zl");
        RawReceiptExtraction result = reader.extract(new ByteArrayInputStream(receiptPng));

        assertTrue(result.hasBarcode());
        assertEquals("9670484904184040068001027286", result.rawBarcode());
        assertTrue(result.hasOcrAmount());
        assertEquals(2400, result.ocrAmountGrosze());
        assertEquals("PLN 24.00", result.rawOcrText());
    }

    @Test
    void shouldSkipOcrWhenDisabledInProperties() throws Exception {
        ReceiptScannerProperties props = new ReceiptScannerProperties();
        props.setOcrEnabled(false);

        OcrEngine failingEngine = image -> {
            throw new AssertionError("OCR engine should not be invoked when ocrEnabled=false");
        };
        BarcodeAndOcrReceiptReader reader = new BarcodeAndOcrReceiptReader(
                new BarcodeOnlyReceiptReader(),
                new AmountRegionCropper(),
                failingEngine,
                new OcrAmountParser(),
                props
        );

        byte[] receiptPng = createSyntheticReceiptPng("201005802016501240264859", "PLN 22.30");
        RawReceiptExtraction result = reader.extract(new ByteArrayInputStream(receiptPng));

        assertEquals("201005802016501240264859", result.rawBarcode());
        assertFalse(result.hasOcrAmount());
        assertNull(result.rawOcrText());
    }

    @Test
    void shouldRunBannerAndFullReceiptOcrConcurrentlyAndParseItems() throws Exception {
        ReceiptScannerProperties props = new ReceiptScannerProperties();
        props.setOcrEnabled(true);
        props.setFullReceiptOcrEnabled(true);

        CountDownLatch bothStarted = new CountDownLatch(2);
        AtomicBoolean ranConcurrently = new AtomicBoolean(false);
        OcrEngine concurrentEngine = new OcrEngine() {
            @Override
            public Optional<String> recognizeText(BufferedImage image) {
                bothStarted.countDown();
                awaitBoth();
                return Optional.of("PLN 24.00");
            }

            @Override
            public Optional<String> recognizeFullText(BufferedImage image) {
                bothStarted.countDown();
                awaitBoth();
                return Optional.of("Kaufland\n1 x Skrzynka Kozel 8,00zl\n2 x Skrzynka Lech 16,00zl\n3 24,00zl");
            }

            private void awaitBoth() {
                try {
                    if (bothStarted.await(2, TimeUnit.SECONDS)) {
                        ranConcurrently.set(true);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        };

        BarcodeAndOcrReceiptReader reader = new BarcodeAndOcrReceiptReader(
                new BarcodeOnlyReceiptReader(),
                new AmountRegionCropper(),
                concurrentEngine,
                new OcrAmountParser(),
                props
        );

        byte[] receiptPng = createSyntheticReceiptPng("9670484904184040068001027286", "24,00zl");
        RawReceiptExtraction result = reader.extract(new ByteArrayInputStream(receiptPng));

        assertTrue(ranConcurrently.get());
        assertEquals(2400, result.ocrAmountGrosze());
        assertEquals(2, result.items().size());
        assertEquals(3, result.printedTotalItemsCount());
        assertEquals(2400, result.printedSummaryAmountGrosze());
    }

    private static byte[] createSyntheticReceiptPng(String code, String bannerText) throws Exception {
        BitMatrix matrix = new MultiFormatWriter().encode(code, BarcodeFormat.CODE_128, 520, 120);
        BufferedImage barcodeImg = MatrixToImageWriter.toBufferedImage(matrix);

        BufferedImage receipt = new BufferedImage(640, 420, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = receipt.createGraphics();
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, 640, 420);
        g2d.setColor(Color.BLACK);
        g2d.fillRect(60, 70, 520, 90);
        g2d.setColor(Color.WHITE);
        g2d.setFont(new Font(Font.MONOSPACED, Font.BOLD, 42));
        g2d.drawString(bannerText, 140, 130);
        g2d.drawImage(barcodeImg, 60, 175, null);
        g2d.dispose();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(receipt, "png", out);
        return out.toByteArray();
    }
}
