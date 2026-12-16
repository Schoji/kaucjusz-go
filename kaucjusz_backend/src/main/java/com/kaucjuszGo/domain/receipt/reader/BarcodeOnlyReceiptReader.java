package com.kaucjuszGo.domain.receipt.reader;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferByte;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.Result;
import com.google.zxing.ResultPoint;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.BitArray;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.oned.MultiFormatOneDReader;

@Component
public class BarcodeOnlyReceiptReader implements ReceiptReader {

    private static final Logger log = LoggerFactory.getLogger(BarcodeOnlyReceiptReader.class);
    private static final int MIN_VOUCHER_BARCODE_LENGTH = 16;
    // Minimalny 16-cyfrowy CODE_128 (Code Set C) ma 67 paskow / 66 przejsc; odrzucamy puste wiersze
    private static final int MIN_ROW_TRANSITIONS = 45;
    private static final int ENHANCED_ROW_STEP = 4;
    private static final int LOCAL_THRESHOLD_RADIUS = 20;
    private static final int LOCAL_THRESHOLD_BIAS = 8;
    // Jednowymiarowy filtr wyostrzajacy [-2, 5, -2] poprawiajacy krawedzie pionowych paskow po skosie/kompresji
    private static final int HORIZONTAL_SHARPEN_WEIGHT = 2;
    private static final int[] ROTATION_ANGLES = {
            0, -5, 5, -10, 10, -15, 15, -20, 20, -25, 25, -30, 30, -35, 35, 90, 180, 270
    };

    private final Map<DecodeHintType, Object> decodeHints;

    public BarcodeOnlyReceiptReader() {
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, List.of(
                BarcodeFormat.CODE_128,
                BarcodeFormat.ITF,
                BarcodeFormat.EAN_13,
                BarcodeFormat.CODE_39
        ));
        this.decodeHints = Map.copyOf(hints);
    }

    @Override
    public RawReceiptExtraction extract(InputStream imageStream) {
        if (imageStream == null) {
            return new RawReceiptExtraction(null, null);
        }

        final BufferedImage originalImage;
        try {
            originalImage = ImageIO.read(imageStream);
        } catch (IOException e) {
            log.warn("Failed to read receipt image stream", e);
            return new RawReceiptExtraction(null, null);
        }

        if (originalImage == null) {
            log.warn("Uploaded file is not a supported image format");
            return new RawReceiptExtraction(null, null);
        }

        return extract(originalImage);
    }

    public RawReceiptExtraction extract(BufferedImage originalImage) {
        if (originalImage == null) {
            return new RawReceiptExtraction(null, null);
        }

        BufferedImage grayscaleImage = toGrayscale(originalImage);
        FallbackHolder shortFallback = new FallbackHolder();

        // Przebieg 1 (szybki): standardowy odczyt ZXing po globalnym histogramie wiersza
        MultiFormatReader fastReader = new MultiFormatReader();
        fastReader.setHints(decodeHints);
        for (int angle : ROTATION_ANGLES) {
            BufferedImage candidate = (angle == 0) ? grayscaleImage : rotateImage(grayscaleImage, angle);
            Optional<Result> decoded = tryDecodeFast(candidate, fastReader);
            if (decoded.isPresent()) {
                Optional<RawReceiptExtraction> voucher = acceptOrRememberShort(
                        decoded.get(), angle, candidate.getWidth(), candidate.getHeight(), "fast", shortFallback);
                if (voucher.isPresent()) {
                    return voucher.get();
                }
            }
        }

        // Przebieg 2 (awaryjny): adaptacyjna binaryzacja 2D, progowanie lokalne i wyostrzenie poziome.
        // W ZXing 3.5.3 HybridBinarizer dziedziczy getBlackRow() z GlobalHistogramBinarizer (1 prog na caly wiersz),
        // wiec cienie i ciemne tlo psuly odczyt 1D. Tutaj pobieramy prawdziwa macierz 2D blokow 40x40.
        MultiFormatOneDReader oneDReader = new MultiFormatOneDReader(decodeHints);
        for (int angle : ROTATION_ANGLES) {
            BufferedImage candidate = (angle == 0) ? grayscaleImage : rotateImage(grayscaleImage, angle);
            int width = candidate.getWidth();
            int height = candidate.getHeight();
            byte[] grayBytes = extractGrayBytes(candidate);

            Optional<RawReceiptExtraction> hybridMatrix = decodeViaHybridMatrix(
                    grayBytes, width, height, oneDReader, angle, "hybrid-2d", shortFallback);
            if (hybridMatrix.isPresent()) {
                return hybridMatrix.get();
            }

            Optional<RawReceiptExtraction> localMean = decodeViaLocalMean(
                    grayBytes, width, height, oneDReader, angle, shortFallback);
            if (localMean.isPresent()) {
                return localMean.get();
            }

            if (width >= 3) {
                byte[] sharpened = sharpenHorizontally(grayBytes, width, height);
                Optional<RawReceiptExtraction> sharpenedHybrid = decodeViaHybridMatrix(
                        sharpened, width, height, oneDReader, angle, "sharpen-hybrid-2d", shortFallback);
                if (sharpenedHybrid.isPresent()) {
                    return sharpenedHybrid.get();
                }
            }
        }

        if (shortFallback.value != null) {
            log.debug("Falling back to short barcode [format={}]: {}",
                    shortFallback.value.barcodeFormat(), shortFallback.value.rawBarcode());
            return shortFallback.value;
        }

        log.info("No barcode found in receipt image across tested rotation angles");
        return new RawReceiptExtraction(null, null);
    }

    private Optional<Result> tryDecodeFast(BufferedImage grayscaleImage, MultiFormatReader reader) {
        // BufferedImageLuminanceSource wspiera obrot 90° wewnatrz TRY_HARDER (np. kody pionowe i 90°±35°)
        LuminanceSource source = new BufferedImageLuminanceSource(grayscaleImage);
        try {
            return Optional.ofNullable(reader.decodeWithState(new BinaryBitmap(new GlobalHistogramBinarizer(source))));
        } catch (NotFoundException e) {
            return Optional.empty();
        } finally {
            reader.reset();
        }
    }

    private Optional<RawReceiptExtraction> decodeViaHybridMatrix(
            byte[] grayBytes,
            int width,
            int height,
            MultiFormatOneDReader oneDReader,
            int angle,
            String mode,
            FallbackHolder shortFallback
    ) {
        LuminanceSource source = new PlanarYUVLuminanceSource(
                grayBytes, width, height, 0, 0, width, height, false);
        final BitMatrix blackMatrix;
        try {
            blackMatrix = new HybridBinarizer(source).getBlackMatrix();
        } catch (NotFoundException e) {
            return Optional.empty();
        }

        BitArray row = new BitArray(width);
        int middleY = height / 2;
        int maxSteps = (height / ENHANCED_ROW_STEP) + 1;
        for (int i = 0; i < maxSteps; i++) {
            int y = centerOutwardRow(middleY, i);
            if (y < 0 || y >= height) {
                continue;
            }
            blackMatrix.getRow(y, row);
            if (countTransitionsUpTo(row, width, MIN_ROW_TRANSITIONS) < MIN_ROW_TRANSITIONS) {
                continue;
            }
            Result result = tryDecodeRow(oneDReader, y, row, width);
            if (result != null) {
                Optional<RawReceiptExtraction> voucher = acceptOrRememberShort(
                        result, angle, width, height, mode, shortFallback);
                if (voucher.isPresent()) {
                    return voucher;
                }
            }
        }
        return Optional.empty();
    }

    private Optional<RawReceiptExtraction> decodeViaLocalMean(
            byte[] grayBytes,
            int width,
            int height,
            MultiFormatOneDReader oneDReader,
            int angle,
            FallbackHolder shortFallback
    ) {
        int[] prefixSum = new int[width + 1];
        BitArray row = new BitArray(width);
        int middleY = height / 2;
        int maxSteps = (height / ENHANCED_ROW_STEP) + 1;
        for (int i = 0; i < maxSteps; i++) {
            int y = centerOutwardRow(middleY, i);
            if (y < 0 || y >= height) {
                continue;
            }
            int rowOffset = y * width;
            for (int x = 0; x < width; x++) {
                prefixSum[x + 1] = prefixSum[x] + (grayBytes[rowOffset + x] & 0xFF);
            }
            row.clear();
            int transitions = 0;
            boolean previousBlack = false;
            for (int x = 0; x < width; x++) {
                int pixel = grayBytes[rowOffset + x] & 0xFF;
                int windowStart = Math.max(0, x - LOCAL_THRESHOLD_RADIUS);
                int windowEnd = Math.min(width - 1, x + LOCAL_THRESHOLD_RADIUS);
                int windowSum = prefixSum[windowEnd + 1] - prefixSum[windowStart];
                int windowLength = windowEnd - windowStart + 1;
                boolean isBlack = (pixel - LOCAL_THRESHOLD_BIAS) * windowLength < windowSum;
                if (isBlack) {
                    row.set(x);
                }
                if (isBlack != previousBlack) {
                    transitions++;
                    previousBlack = isBlack;
                }
            }
            if (transitions < MIN_ROW_TRANSITIONS) {
                continue;
            }
            Result result = tryDecodeRow(oneDReader, y, row, width);
            if (result != null) {
                Optional<RawReceiptExtraction> voucher = acceptOrRememberShort(
                        result, angle, width, height, "local-mean", shortFallback);
                if (voucher.isPresent()) {
                    return voucher;
                }
            }
        }
        return Optional.empty();
    }

    private Result tryDecodeRow(MultiFormatOneDReader reader, int y, BitArray row, int width) {
        try {
            return reader.decodeRow(y, row, decodeHints);
        } catch (ReaderException ignored) {
            // Probujemy rowniez odczytu w przeciwna strone (paragon do gory nogami)
        }
        row.reverse();
        try {
            Result reversed = reader.decodeRow(y, row, decodeHints);
            flipResultPointsHorizontally(reversed, width);
            return reversed;
        } catch (ReaderException ignored) {
            return null;
        }
    }

    private static Optional<RawReceiptExtraction> acceptOrRememberShort(
            Result result,
            int angle,
            int imgWidth,
            int imgHeight,
            String mode,
            FallbackHolder shortFallback
    ) {
        String normalized = normalizeBarcodeText(result.getText());
        String format = result.getBarcodeFormat() != null
                ? result.getBarcodeFormat().name()
                : "UNKNOWN";
        if (normalized != null && normalized.length() >= MIN_VOUCHER_BARCODE_LENGTH) {
            BarcodeBounds bounds = extractBounds(result, angle, imgWidth, imgHeight);
            log.debug("Decoded barcode [mode={}, format={}, rotation={}]: {}", mode, format, angle, normalized);
            return Optional.of(new RawReceiptExtraction(normalized, format, bounds, null, null));
        }
        if (shortFallback.value == null && normalized != null && !normalized.isEmpty()) {
            BarcodeBounds bounds = extractBounds(result, angle, imgWidth, imgHeight);
            shortFallback.value = new RawReceiptExtraction(normalized, format, bounds, null, null);
        }
        return Optional.empty();
    }

    private static BufferedImage toGrayscale(BufferedImage src) {
        int width = src.getWidth();
        int height = src.getHeight();
        if (src.getType() == BufferedImage.TYPE_BYTE_GRAY && src.getRaster().getParent() == null) {
            DataBuffer buffer = src.getRaster().getDataBuffer();
            if (buffer instanceof DataBufferByte byteBuffer
                    && byteBuffer.getOffset() == 0
                    && byteBuffer.getData().length == width * height) {
                return src;
            }
        }
        byte[] luminance = new BufferedImageLuminanceSource(src).getMatrix();
        BufferedImage grayscale = new BufferedImage(width, height, BufferedImage.TYPE_BYTE_GRAY);
        byte[] target = ((DataBufferByte) grayscale.getRaster().getDataBuffer()).getData();
        System.arraycopy(luminance, 0, target, 0, luminance.length);
        return grayscale;
    }

    private static byte[] extractGrayBytes(BufferedImage grayscaleImage) {
        return ((DataBufferByte) grayscaleImage.getRaster().getDataBuffer()).getData();
    }

    private static byte[] sharpenHorizontally(byte[] grayBytes, int width, int height) {
        byte[] sharpened = new byte[grayBytes.length];
        int centerWeight = 1 + 2 * HORIZONTAL_SHARPEN_WEIGHT;
        for (int y = 0; y < height; y++) {
            int rowOffset = y * width;
            sharpened[rowOffset] = grayBytes[rowOffset];
            sharpened[rowOffset + width - 1] = grayBytes[rowOffset + width - 1];
            for (int x = 1; x < width - 1; x++) {
                int center = grayBytes[rowOffset + x] & 0xFF;
                int left = grayBytes[rowOffset + x - 1] & 0xFF;
                int right = grayBytes[rowOffset + x + 1] & 0xFF;
                int value = centerWeight * center - HORIZONTAL_SHARPEN_WEIGHT * (left + right);
                sharpened[rowOffset + x] = (byte) (value < 0 ? 0 : Math.min(255, value));
            }
        }
        return sharpened;
    }

    private static int centerOutwardRow(int middleY, int index) {
        int stepOffset = (index + 1) / 2;
        boolean below = (index & 1) == 0;
        return middleY + (below ? stepOffset : -stepOffset) * ENHANCED_ROW_STEP;
    }

    private static int countTransitionsUpTo(BitArray row, int width, int limit) {
        int transitions = 0;
        int x = row.getNextSet(0);
        boolean isBlack = true;
        while (x < width && transitions < limit) {
            transitions++;
            x = isBlack ? row.getNextUnset(x) : row.getNextSet(x);
            isBlack = !isBlack;
        }
        return transitions;
    }

    private static void flipResultPointsHorizontally(Result result, int width) {
        ResultPoint[] points = result.getResultPoints();
        if (points == null) {
            return;
        }
        for (int i = 0; i < points.length; i++) {
            if (points[i] != null) {
                points[i] = new ResultPoint(width - points[i].getX() - 1, points[i].getY());
            }
        }
    }

    private static final class FallbackHolder {
        RawReceiptExtraction value;
    }

    private static String normalizeBarcodeText(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.trim().replaceAll("\\s+", "");
    }

    private static BarcodeBounds extractBounds(Result result, int angle, int imgWidth, int imgHeight) {
        ResultPoint[] points = result.getResultPoints();
        if (points == null || points.length < 2 || points[0] == null || points[1] == null) {
            return null;
        }
        float x0 = points[0].getX();
        float y0 = points[0].getY();
        float x1 = points[1].getX();
        float y1 = points[1].getY();

        // ZXing TRY_HARDER potrafi odczytac kod pionowy bez naszego obrotu (dx ~ 0, dy > 0)
        if (Math.abs(y1 - y0) > Math.abs(x1 - x0)) {
            int minY = Math.round(Math.min(y0, y1));
            int maxY = Math.round(Math.max(y0, y1));
            int avgX = Math.round((x0 + x1) / 2.0f);
            if (y0 < y1) {
                // Kod skierowany w dol (paragon obrocony 90° w prawo) -> prostujemy o +270° (-90°)
                int effectiveAngle = (angle + 270) % 360;
                return new BarcodeBounds(minY, maxY, imgWidth - 1 - avgX, effectiveAngle, false);
            } else {
                // Kod skierowany w gore (paragon obrocony 90° w lewo) -> prostujemy o +90°
                int effectiveAngle = (angle + 90) % 360;
                return new BarcodeBounds(imgHeight - 1 - maxY, imgHeight - 1 - minY, avgX, effectiveAngle, false);
            }
        }

        int minX = Math.round(Math.min(x0, x1));
        int maxX = Math.round(Math.max(x0, x1));
        int centerY = Math.round((y0 + y1) / 2.0f);
        boolean upsideDown = x0 > x1;
        return new BarcodeBounds(minX, maxX, centerY, angle, upsideDown);
    }

    public static BufferedImage rotateImage(BufferedImage src, int degrees) {
        double radians = Math.toRadians(degrees);
        double sin = Math.abs(Math.sin(radians));
        double cos = Math.abs(Math.cos(radians));
        int newWidth = (int) Math.floor(src.getWidth() * cos + src.getHeight() * sin);
        int newHeight = (int) Math.floor(src.getHeight() * cos + src.getWidth() * sin);

        int imageType = src.getType() == BufferedImage.TYPE_CUSTOM
                ? BufferedImage.TYPE_INT_RGB
                : src.getType();
        BufferedImage rotated = new BufferedImage(newWidth, newHeight, imageType);
        Graphics2D g2d = rotated.createGraphics();
        try {
            g2d.setColor(Color.WHITE);
            g2d.fillRect(0, 0, newWidth, newHeight);
            g2d.setRenderingHint(
                    RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR
            );
            AffineTransform at = new AffineTransform();
            at.translate((newWidth - src.getWidth()) / 2.0, (newHeight - src.getHeight()) / 2.0);
            at.rotate(radians, src.getWidth() / 2.0, src.getHeight() / 2.0);
            g2d.setTransform(at);
            g2d.drawImage(src, 0, 0, null);
        } finally {
            g2d.dispose();
        }
        return rotated;
    }
}
