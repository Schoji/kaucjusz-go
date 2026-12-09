package com.kaucjuszGo.domain.receipt.ocr;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.reader.BarcodeBounds;
import com.kaucjuszGo.domain.receipt.reader.BarcodeOnlyReceiptReader;

@Component
public class AmountRegionCropper {

    private static final double REGION_HEIGHT_TO_BARCODE_WIDTH_RATIO = 0.25;
    private static final double MAX_BARCODE_SCAN_UP_RATIO = 0.60;
    private static final double HORIZONTAL_PADDING_RATIO = 0.11;
    private static final double BARCODE_TRANSITION_KEEP_RATIO = 0.65;
    private static final int BARCODE_MIN_ABSOLUTE_TRANSITIONS = 40;
    private static final int SUB_BAND_MIN_TRANSITIONS = 10;
    private static final int MIN_BARCODE_WIDTH_FOR_DESKEW = 120;
    private static final double MIN_DESKEW_DEGREES = 2.0;
    private static final double MAX_DESKEW_DEGREES = 25.0;
    private static final double DARK_BANNER_MIN_PIXEL_RATIO = 0.35;
    private static final int MIN_OCR_INPUT_HEIGHT_PX = 90;
    private static final int OCR_WHITE_BORDER_PX = 20;
    private static final int MIN_REMAINING_INK_PIXELS = 20;
    private static final double FULL_STRIP_SIDE_PADDING_RATIO = 0.22;
    private static final double FULL_STRIP_ABOVE_BARCODE_RATIO = 1.65;
    private static final double FULL_STRIP_BELOW_BARCODE_RATIO = 2.40;
    private static final int FULL_STRIP_MAX_WIDTH_PX = 850;

    public record PreparedOcrRegion(
            BufferedImage image,
            boolean invertedBannerDetected,
            double averageLuminance
    ) {
    }

    public record AlignedBarcodeCrop(
            BufferedImage alignedImage,
            int barcodeMinX,
            int barcodeMaxX,
            int barcodeTopY,
            int cropX,
            int cropY,
            int cropWidth,
            int cropHeight,
            double appliedDeskewDegrees,
            BufferedImage rawCrop
    ) {
    }

    /**
     * Wyprostowuje obraz wedlug danych z ZXing, doprostowuje resztkowy przechył kodu (fine deskew),
     * wycina strefe z kwota tuz nad kodem i przygotowuje obraz pod OCR
     * (automatycznie odwraca kolory dla ciemnych banerow Lidl/Biedronka/Dino/Kaufland,
     * a zostawia normalne tlo dla paragonow z jasnym paskiem, np. Lewiatan).
     */
    public PreparedOcrRegion cropAndPrepareAboveBarcode(BufferedImage originalImage, BarcodeBounds bounds) {
        AlignedBarcodeCrop alignedCrop = locateAndCropAboveBarcode(originalImage, bounds);
        if (alignedCrop == null) {
            return null;
        }
        return prepareRegionForOcr(alignedCrop.rawCrop());
    }

    public AlignedBarcodeCrop locateAndCropAboveBarcode(BufferedImage originalImage, BarcodeBounds bounds) {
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
        double appliedDeskew = 0.0;

        // ZXing potrafi odczytac kod juz przy ~15° przechyłu — mierzymy nachylenie gornej
        // krawedzi kodu (lewo/srodek/prawo) i doprostowujemy obraz przed wycieciem paska kwoty
        DeskewEstimate deskew = estimateBarcodeDeskew(aligned, minX, maxX, centerY, barcodeWidth);
        if (deskew != null) {
            double degrees = deskew.correctionDegrees();
            AffineTransform at = createRotationTransform(aligned.getWidth(), aligned.getHeight(), degrees);
            aligned = rotateImagePrecise(aligned, degrees, at);

            Point2D topLeft = at.transform(new Point2D.Double(minX, deskew.topAtMinX()), null);
            Point2D topRight = at.transform(new Point2D.Double(maxX, deskew.topAtMaxX()), null);
            Point2D centerPt = at.transform(new Point2D.Double((minX + maxX) / 2.0, centerY), null);

            minX = clamp((int) Math.round(Math.min(topLeft.getX(), topRight.getX())), 0, aligned.getWidth() - 1);
            maxX = clamp((int) Math.round(Math.max(topLeft.getX(), topRight.getX())), minX + 1, aligned.getWidth() - 1);
            centerY = clamp((int) Math.round(centerPt.getY()), 0, aligned.getHeight() - 1);
            barcodeWidth = maxX - minX;
            appliedDeskew = degrees;
        }

        int barcodeTopY = findBarcodeTopY(aligned, minX, maxX, centerY, barcodeWidth, BARCODE_MIN_ABSOLUTE_TRANSITIONS);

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
        return new AlignedBarcodeCrop(
                aligned,
                minX,
                maxX,
                barcodeTopY,
                cropX,
                cropY,
                cropWidth,
                cropHeight,
                appliedDeskew,
                rawCrop
        );
    }

    private record DeskewEstimate(double correctionDegrees, double topAtMinX, double topAtMaxX) {
    }

    private static DeskewEstimate estimateBarcodeDeskew(
            BufferedImage image,
            int minX,
            int maxX,
            int centerY,
            int barcodeWidth
    ) {
        if (barcodeWidth < MIN_BARCODE_WIDTH_FOR_DESKEW) {
            return null;
        }

        int leftX0 = clamp(minX + (int) Math.round(barcodeWidth * 0.05), 0, image.getWidth() - 2);
        int leftX1 = clamp(minX + (int) Math.round(barcodeWidth * 0.35), leftX0 + 1, image.getWidth() - 1);
        int midX0 = clamp(minX + (int) Math.round(barcodeWidth * 0.35), 0, image.getWidth() - 2);
        int midX1 = clamp(minX + (int) Math.round(barcodeWidth * 0.65), midX0 + 1, image.getWidth() - 1);
        int rightX0 = clamp(minX + (int) Math.round(barcodeWidth * 0.65), 0, image.getWidth() - 2);
        int rightX1 = clamp(minX + (int) Math.round(barcodeWidth * 0.95), rightX0 + 1, image.getWidth() - 1);

        if (countRowTransitions(image, leftX0, leftX1, centerY) < SUB_BAND_MIN_TRANSITIONS + 4
                || countRowTransitions(image, rightX0, rightX1, centerY) < SUB_BAND_MIN_TRANSITIONS + 4) {
            return null;
        }

        int topLeft = findBarcodeTopY(image, leftX0, leftX1, centerY, barcodeWidth, SUB_BAND_MIN_TRANSITIONS);
        int topMid = findBarcodeTopY(image, midX0, midX1, centerY, barcodeWidth, SUB_BAND_MIN_TRANSITIONS);
        int topRight = findBarcodeTopY(image, rightX0, rightX1, centerY, barcodeWidth, SUB_BAND_MIN_TRANSITIONS);

        double expectedMid = (topLeft + topRight) / 2.0;
        double maxCollinearityError = Math.max(8.0, Math.abs(topRight - topLeft) * 0.25);
        if (Math.abs(topMid - expectedMid) > maxCollinearityError) {
            return null;
        }

        double leftCenterX = (leftX0 + leftX1) / 2.0;
        double rightCenterX = (rightX0 + rightX1) / 2.0;
        double dx = rightCenterX - leftCenterX;
        double dy = topRight - topLeft;
        if (dx <= 1.0) {
            return null;
        }

        double correctionDegrees = -Math.toDegrees(Math.atan2(dy, dx));
        if (Math.abs(correctionDegrees) < MIN_DESKEW_DEGREES || Math.abs(correctionDegrees) > MAX_DESKEW_DEGREES) {
            return null;
        }

        double slope = dy / dx;
        double topAtMinX = topLeft + slope * (minX - leftCenterX);
        double topAtMaxX = topLeft + slope * (maxX - leftCenterX);
        return new DeskewEstimate(correctionDegrees, topAtMinX, topAtMaxX);
    }

    private static AffineTransform createRotationTransform(int srcW, int srcH, double degrees) {
        double radians = Math.toRadians(degrees);
        double sin = Math.abs(Math.sin(radians));
        double cos = Math.abs(Math.cos(radians));
        int newW = (int) Math.floor(srcW * cos + srcH * sin);
        int newH = (int) Math.floor(srcH * cos + srcW * sin);

        AffineTransform at = new AffineTransform();
        at.translate((newW - srcW) / 2.0, (newH - srcH) / 2.0);
        at.rotate(radians, srcW / 2.0, srcH / 2.0);
        return at;
    }

    private static BufferedImage rotateImagePrecise(BufferedImage src, double degrees, AffineTransform at) {
        double radians = Math.toRadians(degrees);
        double sin = Math.abs(Math.sin(radians));
        double cos = Math.abs(Math.cos(radians));
        int newW = (int) Math.floor(src.getWidth() * cos + src.getHeight() * sin);
        int newH = (int) Math.floor(src.getHeight() * cos + src.getWidth() * sin);

        int imageType = src.getType() == BufferedImage.TYPE_CUSTOM
                ? BufferedImage.TYPE_INT_RGB
                : src.getType();
        BufferedImage rotated = new BufferedImage(newW, newH, imageType);
        Graphics2D g2d = rotated.createGraphics();
        try {
            g2d.setColor(Color.WHITE);
            g2d.fillRect(0, 0, newW, newH);
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g2d.setTransform(at);
            g2d.drawImage(src, 0, 0, null);
        } finally {
            g2d.dispose();
        }
        return rotated;
    }

    /**
     * Zamienia wycinek na skale szarosci, wykrywa ciemny baner, opcjonalnie odwraca kolory (negatyw),
     * wykonuje progowanie Otsu do czystej czerni/bieli, usuwa ramki przylegajace do krawedzi (BFS)
     * oraz dodaje bialy margines (quiet zone) pod Tesseract OCR.
     */
    public PreparedOcrRegion prepareRegionForOcr(BufferedImage rawCrop) {
        BufferedImage working = rawCrop.getHeight() < MIN_OCR_INPUT_HEIGHT_PX
                ? scaleImage(rawCrop, 2)
                : rawCrop;

        int width = working.getWidth();
        int height = working.getHeight();
        int[] grayPixels = new int[width * height];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int rgb = working.getRGB(x, y);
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

        int range = Math.max(1, maxVal - minVal);
        int[] stretched = new int[grayPixels.length];
        for (int i = 0; i < grayPixels.length; i++) {
            stretched[i] = ((grayPixels[i] - minVal) * 255) / range;
        }

        // Progowanie Otsu rozdziela tusz (0) od tla (255) niezaleznie od oswietlenia zdjecia
        int threshold = computeOtsuThreshold(stretched);
        boolean[] isBlack = new boolean[stretched.length];
        for (int i = 0; i < stretched.length; i++) {
            isBlack[i] = stretched[i] < threshold;
        }

        // Usuwamy czarne bloki dotykajace krawedzi kadru (odwrocony bialy papier, resztki kodu
        // kreskowego, obciete napisy u gory) — zostaja tylko czyste litery kwoty w srodku
        boolean[] cleanedBlack = clearBorderConnectedBlack(isBlack, width, height);

        BufferedImage binaryImg = toTightBinaryImage(cleanedBlack, width, height);
        BufferedImage withQuietZone = addWhiteBorder(binaryImg, OCR_WHITE_BORDER_PX);

        return new PreparedOcrRegion(withQuietZone, darkBanner, averageLuminance);
    }

    /**
     * Wycina pionowy pas samego paragonu (naglowek sklepu + stopka z data/maszyna)
     * na bazie juz wyprostowanego obrazu z kodem kreskowym, odcinajac tlo i sasiednie paragony.
     */
    public BufferedImage cropFullReceiptStrip(AlignedBarcodeCrop alignedCrop) {
        if (alignedCrop == null || alignedCrop.alignedImage() == null) {
            return null;
        }
        BufferedImage img = alignedCrop.alignedImage();
        int bw = Math.max(20, alignedCrop.barcodeMaxX() - alignedCrop.barcodeMinX());

        int padX = (int) Math.round(bw * FULL_STRIP_SIDE_PADDING_RATIO);
        int x0 = clamp(alignedCrop.barcodeMinX() - padX, 0, img.getWidth() - 1);
        int x1 = clamp(alignedCrop.barcodeMaxX() + padX, x0 + 1, img.getWidth());

        int y0 = clamp(alignedCrop.barcodeTopY() - (int) Math.round(bw * FULL_STRIP_ABOVE_BARCODE_RATIO), 0, img.getHeight() - 1);
        int y1 = clamp(alignedCrop.barcodeTopY() + (int) Math.round(bw * FULL_STRIP_BELOW_BARCODE_RATIO), y0 + 1, img.getHeight());

        int w = x1 - x0;
        int h = y1 - y0;
        if (w < 40 || h < 40) {
            return null;
        }

        BufferedImage strip = img.getSubimage(x0, y0, w, h);
        int targetW = w > FULL_STRIP_MAX_WIDTH_PX ? FULL_STRIP_MAX_WIDTH_PX : w;
        int targetH = w > FULL_STRIP_MAX_WIDTH_PX
                ? Math.max(40, (int) Math.round((double) h * targetW / w))
                : h;

        BufferedImage gray = new BufferedImage(targetW, targetH, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = gray.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(strip, 0, 0, targetW, targetH, null);
        } finally {
            g.dispose();
        }
        return gray;
    }

    private static BufferedImage scaleImage(BufferedImage src, int factor) {
        int newW = src.getWidth() * factor;
        int newH = src.getHeight() * factor;
        BufferedImage scaled = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = scaled.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(src, 0, 0, newW, newH, null);
        } finally {
            g.dispose();
        }
        return scaled;
    }

    private static int computeOtsuThreshold(int[] pixels) {
        int[] histogram = new int[256];
        for (int v : pixels) {
            histogram[v]++;
        }

        int total = pixels.length;
        double sumAll = 0;
        for (int i = 0; i < 256; i++) {
            sumAll += (double) i * histogram[i];
        }

        double sumBackground = 0;
        int weightBackground = 0;
        double maxVariance = -1.0;
        int bestThreshold = 128;

        for (int t = 0; t < 256; t++) {
            weightBackground += histogram[t];
            if (weightBackground == 0) {
                continue;
            }
            int weightForeground = total - weightBackground;
            if (weightForeground == 0) {
                break;
            }

            sumBackground += (double) t * histogram[t];
            double meanBackground = sumBackground / weightBackground;
            double meanForeground = (sumAll - sumBackground) / weightForeground;
            double diff = meanBackground - meanForeground;
            double betweenVariance = (double) weightBackground * weightForeground * diff * diff;

            if (betweenVariance > maxVariance) {
                maxVariance = betweenVariance;
                bestThreshold = t;
            }
        }
        return bestThreshold;
    }

    private static boolean[] clearBorderConnectedBlack(boolean[] isBlack, int width, int height) {
        boolean[] result = isBlack.clone();
        ArrayDeque<Integer> queue = new ArrayDeque<>();

        for (int x = 0; x < width; x++) {
            enqueueIfBlack(result, queue, x);
            enqueueIfBlack(result, queue, (height - 1) * width + x);
        }
        for (int y = 1; y < height - 1; y++) {
            enqueueIfBlack(result, queue, y * width);
            enqueueIfBlack(result, queue, y * width + (width - 1));
        }

        while (!queue.isEmpty()) {
            int idx = queue.poll();
            int x = idx % width;
            int y = idx / width;

            if (x > 0) enqueueIfBlack(result, queue, idx - 1);
            if (x < width - 1) enqueueIfBlack(result, queue, idx + 1);
            if (y > 0) enqueueIfBlack(result, queue, idx - width);
            if (y < height - 1) enqueueIfBlack(result, queue, idx + width);
        }

        int remainingBlack = 0;
        for (boolean b : result) {
            if (b) {
                remainingBlack++;
            }
        }
        return remainingBlack >= MIN_REMAINING_INK_PIXELS ? result : isBlack;
    }

    private static void enqueueIfBlack(boolean[] pixels, ArrayDeque<Integer> queue, int idx) {
        if (pixels[idx]) {
            pixels[idx] = false;
            queue.add(idx);
        }
    }

    private static BufferedImage toTightBinaryImage(boolean[] isBlack, int width, int height) {
        int minX = width;
        int minY = height;
        int maxX = -1;
        int maxY = -1;

        for (int y = 0; y < height; y++) {
            int rowOffset = y * width;
            for (int x = 0; x < width; x++) {
                if (isBlack[rowOffset + x]) {
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }

        if (maxX < minX || maxY < minY) {
            minX = 0;
            minY = 0;
            maxX = width - 1;
            maxY = height - 1;
        }

        int outW = maxX - minX + 1;
        int outH = maxY - minY + 1;
        BufferedImage img = new BufferedImage(outW, outH, BufferedImage.TYPE_BYTE_GRAY);

        for (int y = 0; y < outH; y++) {
            int srcRow = (minY + y) * width;
            for (int x = 0; x < outW; x++) {
                int gray = isBlack[srcRow + minX + x] ? 0 : 255;
                int rgb = (gray << 16) | (gray << 8) | gray;
                img.setRGB(x, y, rgb);
            }
        }
        return img;
    }

    private static BufferedImage addWhiteBorder(BufferedImage src, int borderPx) {
        BufferedImage out = new BufferedImage(
                src.getWidth() + 2 * borderPx,
                src.getHeight() + 2 * borderPx,
                BufferedImage.TYPE_BYTE_GRAY
        );
        Graphics2D g = out.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, out.getWidth(), out.getHeight());
            g.drawImage(src, borderPx, borderPx, null);
        } finally {
            g.dispose();
        }
        return out;
    }

    private static int findBarcodeTopY(
            BufferedImage image,
            int minX,
            int maxX,
            int centerY,
            int barcodeWidth,
            int minAbsoluteTransitions
    ) {
        int maxTravel = Math.max(15, (int) Math.round(barcodeWidth * MAX_BARCODE_SCAN_UP_RATIO));
        int minAllowedY = Math.max(0, centerY - maxTravel);
        int centerTransitions = countRowTransitions(image, minX, maxX, centerY);
        int minBarcodeTransitions = Math.max(
                minAbsoluteTransitions,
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
