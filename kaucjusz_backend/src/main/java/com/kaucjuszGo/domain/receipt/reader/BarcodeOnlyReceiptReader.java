package com.kaucjuszGo.domain.receipt.reader;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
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
import com.google.zxing.Result;
import com.google.zxing.ResultPoint;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;

@Component
public class BarcodeOnlyReceiptReader implements ReceiptReader {

    private static final Logger log = LoggerFactory.getLogger(BarcodeOnlyReceiptReader.class);
    private static final int MIN_VOUCHER_BARCODE_LENGTH = 16;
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

        RawReceiptExtraction shortFallback = null;

        for (int angle : ROTATION_ANGLES) {
            BufferedImage candidate = (angle == 0) ? originalImage : rotateImage(originalImage, angle);
            Optional<Result> decoded = tryDecodeBarcode(candidate);
            if (decoded.isPresent()) {
                Result result = decoded.get();
                String normalized = normalizeBarcodeText(result.getText());
                String format = result.getBarcodeFormat() != null
                        ? result.getBarcodeFormat().name()
                        : "UNKNOWN";
                if (normalized != null && normalized.length() >= MIN_VOUCHER_BARCODE_LENGTH) {
                    BarcodeBounds bounds = extractBounds(result, angle, candidate.getWidth(), candidate.getHeight());
                    log.debug("Decoded barcode [format={}, rotation={}]: {}", format, angle, normalized);
                    return new RawReceiptExtraction(normalized, format, bounds, null, null);
                }
                if (shortFallback == null && normalized != null && !normalized.isEmpty()) {
                    BarcodeBounds bounds = extractBounds(result, angle, candidate.getWidth(), candidate.getHeight());
                    shortFallback = new RawReceiptExtraction(normalized, format, bounds, null, null);
                }
            }
        }

        if (shortFallback != null) {
            log.debug("Falling back to short barcode [format={}]: {}",
                    shortFallback.barcodeFormat(), shortFallback.rawBarcode());
            return shortFallback;
        }

        log.info("No barcode found in receipt image across tested rotation angles");
        return new RawReceiptExtraction(null, null);
    }

    private Optional<Result> tryDecodeBarcode(BufferedImage image) {
        LuminanceSource source = new BufferedImageLuminanceSource(image);

        Optional<Result> hybridResult = decodeWithBitmap(new BinaryBitmap(new HybridBinarizer(source)));
        if (hybridResult.isPresent()) {
            return hybridResult;
        }

        return decodeWithBitmap(new BinaryBitmap(new GlobalHistogramBinarizer(source)));
    }

    private Optional<Result> decodeWithBitmap(BinaryBitmap bitmap) {
        MultiFormatReader reader = new MultiFormatReader();
        reader.setHints(decodeHints);
        try {
            return Optional.ofNullable(reader.decodeWithState(bitmap));
        } catch (NotFoundException e) {
            return Optional.empty();
        } finally {
            reader.reset();
        }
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
