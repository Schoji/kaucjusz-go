package com.kaucjuszGo.domain.receipt.ocr;

import java.awt.image.BufferedImage;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.reader.BarcodeBounds;
import com.kaucjuszGo.domain.receipt.reader.BarcodeOnlyReceiptReader;

@Component
public class AmountRegionCropper {

    private static final double REGION_HEIGHT_TO_BARCODE_WIDTH_RATIO = 0.25;
    private static final double MAX_BARCODE_SCAN_UP_RATIO = 0.50;
    private static final double HORIZONTAL_PADDING_RATIO = 0.05;
    private static final double BARCODE_TRANSITION_KEEP_RATIO = 0.65;
    private static final int BARCODE_MIN_ABSOLUTE_TRANSITIONS = 40;
    private static final double DARK_BANNER_MIN_PIXEL_RATIO = 0.35;

    public record PreparedOcrRegion(
            BufferedImage image,
            boolean invertedBannerDetected,
            double averageLuminance
    ) {
    }

    /**
     * Wyprostowuje obraz wedlug danych z ZXing, wykrywa gorna krawedz kodu kreskowego,
     * wycina strefe z kwota tuz nad kodem i przygotowuje obraz pod OCR
     * (automatycznie odwraca kolory dla ciemnych banerow Lidl/Biedronka/Dino/Kaufland,
     * a zostawia normalne tlo dla paragonow z jasnym paskiem, np. Lewiatan).
     */
    public PreparedOcrRegion cropAndPrepareAboveBarcode(BufferedImage originalImage, BarcodeBounds bounds) {
        if (originalImage == null || bounds == null || bounds.width() <= 0) {
            return null;
        }

        BufferedImage aligned = bounds.rotationDegrees() == 0
                ? originalImage
                : BarcodeOnlyReceiptReader.rotateImage(originalImage, bounds.rotationDegrees());

        int minX = bounds.minX();
        int maxX = bounds.maxX();
        int centerY = bounds.centerY();

        if (bounds.upsideDown()) {
            int w = aligned.getWidth();
            int h = aligned.getHeight();
            aligned = BarcodeOnlyReceiptReader.rotateImage(aligned, 180);
            int newMinX = w - maxX;
            int newMaxX = w - minX;
            minX = newMinX;
            maxX = newMaxX;
            centerY = h - centerY;
        }

        minX = clamp(minX, 0, aligned.getWidth() - 1);
        maxX = clamp(maxX, minX + 1, aligned.getWidth() - 1);
        centerY = clamp(centerY, 0, aligned.getHeight() - 1);

        int barcodeWidth = maxX - minX;
        int barcodeTopY = findBarcodeTopY(aligned, minX, maxX, centerY, barcodeWidth);

        int padX = (int) Math.round(barcodeWidth * HORIZONTAL_PADDING_RATIO);
        int cropX = clamp(minX - padX, 0, aligned.getWidth() - 1);
        int cropRight = clamp(maxX + padX, cropX + 1, aligned.getWidth());
        int cropWidth = cropRight - cropX;

        int regionHeight = Math.max(20, (int) Math.round(barcodeWidth * REGION_HEIGHT_TO_BARCODE_WIDTH_RATIO));
        int cropBottom = clamp(barcodeTopY - 2, 1, aligned.getHeight());
        int cropY = clamp(cropBottom - regionHeight, 0, cropBottom - 1);
        int cropHeight = cropBottom - cropY;

        if (cropWidth < 10 || cropHeight < 10) {
            return null;
        }

        BufferedImage rawCrop = aligned.getSubimage(cropX, cropY, cropWidth, cropHeight);
        return prepareRegionForOcr(rawCrop);
    }

    /**
     * Zamienia wycinek na skale szarosci, wykrywa ciemny baner na podstawie sredniej jasnosci
     * wnetrza wycinka, opcjonalnie odwraca kolory (negatyw) oraz rozciaga kontrast.
     */
    public PreparedOcrRegion prepareRegionForOcr(BufferedImage rawCrop) {
        int width = rawCrop.getWidth();
        int height = rawCrop.getHeight();
        int[] grayPixels = new int[width * height];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int rgb = rawCrop.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                int gray = (int) Math.round(0.299 * r + 0.587 * g + 0.114 * b);
                grayPixels[y * width + x] = gray;
            }
        }

        // Na ciemnym banerze (Lidl/Biedronka/Dino/Kaufland) >35% pikseli to ciemne tlo,
        // a na jasnym tle z czarnym drukiem (Lewiatan) ciemne litery to tylko ~5-15% pikseli
        double averageLuminance = computeCenterAverageLuminance(grayPixels, width, height);
        double darkPixelRatio = computeDarkPixelRatio(grayPixels, width, height);
        boolean darkBanner = darkPixelRatio >= DARK_BANNER_MIN_PIXEL_RATIO;

        int minVal = 255;
        int maxVal = 0;
        for (int i = 0; i < grayPixels.length; i++) {
            int val = darkBanner ? (255 - grayPixels[i]) : grayPixels[i];
            grayPixels[i] = val;
            if (val < minVal) {
                minVal = val;
            }
            if (val > maxVal) {
                maxVal = val;
            }
        }

        BufferedImage prepared = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        int range = Math.max(1, maxVal - minVal);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int stretched = ((grayPixels[y * width + x] - minVal) * 255) / range;
                int grayRgb = (stretched << 16) | (stretched << 8) | stretched;
                prepared.setRGB(x, y, grayRgb);
            }
        }

        return new PreparedOcrRegion(prepared, darkBanner, averageLuminance);
    }

    private static int findBarcodeTopY(
            BufferedImage image,
            int minX,
            int maxX,
            int centerY,
            int barcodeWidth
    ) {
        int maxTravel = Math.max(15, (int) Math.round(barcodeWidth * MAX_BARCODE_SCAN_UP_RATIO));
        int minAllowedY = Math.max(0, centerY - maxTravel);
        int centerTransitions = countRowTransitions(image, minX, maxX, centerY);
        int minBarcodeTransitions = Math.max(
                BARCODE_MIN_ABSOLUTE_TRANSITIONS,
                (int) Math.round(centerTransitions * BARCODE_TRANSITION_KEEP_RATIO)
        );
        int topY = centerY;
        int consecutiveNonBarcodeRows = 0;

        for (int y = centerY; y >= minAllowedY; y--) {
            int transitions = countRowTransitions(image, minX, maxX, y);
            if (transitions >= minBarcodeTransitions) {
                topY = y;
                consecutiveNonBarcodeRows = 0;
            } else {
                consecutiveNonBarcodeRows++;
                if (consecutiveNonBarcodeRows >= 4) {
                    break;
                }
            }
        }
        return topY;
    }

    private static int countRowTransitions(BufferedImage image, int minX, int maxX, int y) {
        int sum = 0;
        int count = maxX - minX + 1;
        int[] luma = new int[count];
        for (int i = 0; i < count; i++) {
            int rgb = image.getRGB(minX + i, y);
            int r = (rgb >> 16) & 0xFF;
            int g = (rgb >> 8) & 0xFF;
            int b = rgb & 0xFF;
            int gVal = (r * 3 + g * 6 + b) / 10;
            luma[i] = gVal;
            sum += gVal;
        }
        int threshold = sum / Math.max(1, count);
        int transitions = 0;
        boolean prevDark = luma[0] < threshold;
        for (int i = 1; i < count; i++) {
            boolean currDark = luma[i] < threshold;
            if (currDark != prevDark) {
                transitions++;
                prevDark = currDark;
            }
        }
        return transitions;
    }

    private static double computeCenterAverageLuminance(int[] grayPixels, int width, int height) {
        int startX = width / 6;
        int endX = Math.max(startX + 1, width - width / 6);
        // Baner z kwota lezy w dolnej czesci wycinka (tuz nad kodem kreskowym)
        int startY = (int) Math.round(height * 0.35);
        int endY = Math.max(startY + 1, (int) Math.round(height * 0.90));

        long sum = 0;
        long count = 0;
        for (int y = startY; y < endY; y++) {
            for (int x = startX; x < endX; x++) {
                sum += grayPixels[y * width + x];
                count++;
            }
        }
        return count == 0 ? 255.0 : (double) sum / count;
    }

    private static double computeDarkPixelRatio(int[] grayPixels, int width, int height) {
        int startX = width / 10;
        int endX = Math.max(startX + 1, width - width / 10);
        int startY = height / 6;
        int endY = Math.max(startY + 1, height - height / 10);

        int rawMin = 255;
        int rawMax = 0;
        for (int y = startY; y < endY; y++) {
            for (int x = startX; x < endX; x++) {
                int v = grayPixels[y * width + x];
                if (v < rawMin) rawMin = v;
                if (v > rawMax) rawMax = v;
            }
        }
        int adaptiveMidpoint = (rawMin + rawMax) / 2;

        long darkCount = 0;
        long total = 0;
        for (int y = startY; y < endY; y++) {
            for (int x = startX; x < endX; x++) {
                if (grayPixels[y * width + x] < adaptiveMidpoint) {
                    darkCount++;
                }
                total++;
            }
        }
        return total == 0 ? 0.0 : (double) darkCount / total;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
