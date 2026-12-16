package com.kaucjuszGo.domain.receipt.reader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;

class BarcodeOnlyReceiptReaderTest {

    private final BarcodeOnlyReceiptReader reader = new BarcodeOnlyReceiptReader();

    @Test
    void shouldDecodeCode128BarcodeAt0Degrees() throws Exception {
        String code = "201000702189501691150423";
        byte[] png = generateBarcodePng(code, 0);

        RawReceiptExtraction result = reader.extract(new ByteArrayInputStream(png));

        assertTrue(result.hasBarcode());
        assertEquals(code, result.rawBarcode());
        assertEquals("CODE_128", result.barcodeFormat());
    }

    @Test
    void shouldDecodeRotatedBarcodeAt90And270Degrees() throws Exception {
        String code = "9803770142779156695912550273";

        RawReceiptExtraction rotated90 = reader.extract(new ByteArrayInputStream(generateBarcodePng(code, 90)));
        RawReceiptExtraction rotated270 = reader.extract(new ByteArrayInputStream(generateBarcodePng(code, 270)));

        assertEquals(code, rotated90.rawBarcode());
        assertEquals(code, rotated270.rawBarcode());
    }

    @Test
    void shouldDecodeTiltedBarcodeAtIntermediateAngles() throws Exception {
        String code = "9809770124479129355601150360";

        RawReceiptExtraction tilted15 = reader.extract(new ByteArrayInputStream(generateBarcodePng(code, 15)));
        RawReceiptExtraction tiltedMinus25 = reader.extract(new ByteArrayInputStream(generateBarcodePng(code, -25)));

        assertEquals(code, tilted15.rawBarcode());
        assertEquals(code, tiltedMinus25.rawBarcode());
    }

    @Test
    void shouldReturnEmptyExtractionForBlankImage() throws Exception {
        BufferedImage blank = new BufferedImage(300, 150, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = blank.createGraphics();
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, 300, 150);
        g2d.dispose();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(blank, "png", out);

        RawReceiptExtraction result = reader.extract(new ByteArrayInputStream(out.toByteArray()));

        assertFalse(result.hasBarcode());
        assertNull(result.rawBarcode());
        assertNull(result.barcodeFormat());
    }

    @Test
    void shouldDecodeBarcodeWithStrongUnevenShadow() throws Exception {
        String code = "201000202050001658189100";
        BufferedImage scene = createShadowedBarcodeScene(code, false);

        RawReceiptExtraction result = reader.extract(new ByteArrayInputStream(toPng(scene)));

        assertEquals(code, result.rawBarcode());
        assertEquals("CODE_128", result.barcodeFormat());
        assertNotNull(result.barcodeBounds());
        assertEquals(0, result.barcodeBounds().rotationDegrees());
        assertFalse(result.barcodeBounds().upsideDown());
    }

    @Test
    void shouldDecodeLowContrastFadedBarcodeOnDarkBackground() throws Exception {
        String code = "9840893215691179205210905156";
        BitMatrix matrix = new MultiFormatWriter().encode(code, BarcodeFormat.CODE_128, 650, 160);

        BufferedImage scene = new BufferedImage(1100, 360, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = scene.createGraphics();
        g2d.setColor(new Color(20, 35, 25));
        g2d.fillRect(0, 0, 1100, 360);
        g2d.setColor(new Color(215, 215, 215));
        g2d.fillRect(190, 70, 720, 220);
        g2d.dispose();

        int fadedBarRgb = new Color(155, 155, 155).getRGB();
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                if (matrix.get(x, y)) {
                    scene.setRGB(225 + x, 100 + y, fadedBarRgb);
                }
            }
        }

        RawReceiptExtraction result = reader.extract(new ByteArrayInputStream(toPng(scene)));

        assertEquals(code, result.rawBarcode());
        assertEquals("CODE_128", result.barcodeFormat());
    }

    @Test
    void shouldDecodeUpsideDownShadowedBarcodeWithUpsideDownFlag() throws Exception {
        String code = "201001502103501880243553";
        BufferedImage scene = createShadowedBarcodeScene(code, true);

        RawReceiptExtraction result = reader.extract(new ByteArrayInputStream(toPng(scene)));

        assertEquals(code, result.rawBarcode());
        assertNotNull(result.barcodeBounds());
        assertEquals(0, result.barcodeBounds().rotationDegrees());
        assertTrue(result.barcodeBounds().upsideDown());
    }

    private static BufferedImage createShadowedBarcodeScene(String code, boolean upsideDown) throws Exception {
        BitMatrix matrix = new MultiFormatWriter().encode(code, BarcodeFormat.CODE_128, 600, 160);
        // Ciemnoszare paski (110) na jasnym papierze (245); plynny cien z lewej strony obniza papier do ~96 (< 110),
        // wiec zaden pojedynczy globalny prog wiersza nie potrafi oddzielic obu stron kodu.
        BufferedImage barcode = new BufferedImage(matrix.getWidth(), matrix.getHeight(), BufferedImage.TYPE_INT_RGB);
        int paperRgb = new Color(245, 245, 245).getRGB();
        int barRgb = new Color(110, 110, 110).getRGB();
        for (int y = 0; y < matrix.getHeight(); y++) {
            for (int x = 0; x < matrix.getWidth(); x++) {
                barcode.setRGB(x, y, matrix.get(x, y) ? barRgb : paperRgb);
            }
        }
        if (upsideDown) {
            barcode = rotate(barcode, 180);
        }

        BufferedImage scene = new BufferedImage(900, 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = scene.createGraphics();
        g2d.setColor(new Color(245, 245, 245));
        g2d.fillRect(0, 0, 900, 300);
        g2d.drawImage(barcode, 150, 70, null);
        g2d.setPaint(new GradientPaint(150, 0, new Color(0, 0, 0, 155), 750, 0, new Color(0, 0, 0, 0)));
        g2d.fillRect(0, 0, 900, 300);
        g2d.dispose();
        return scene;
    }

    private static byte[] toPng(BufferedImage image) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static byte[] generateBarcodePng(String digits, int rotateDegrees) throws Exception {
        BitMatrix matrix = new MultiFormatWriter().encode(digits, BarcodeFormat.CODE_128, 600, 160);
        BufferedImage image = MatrixToImageWriter.toBufferedImage(matrix);
        if (rotateDegrees != 0) {
            image = rotate(image, rotateDegrees);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static BufferedImage rotate(BufferedImage src, int degrees) {
        double radians = Math.toRadians(degrees);
        double sin = Math.abs(Math.sin(radians));
        double cos = Math.abs(Math.cos(radians));
        int newW = (int) Math.floor(src.getWidth() * cos + src.getHeight() * sin);
        int newH = (int) Math.floor(src.getHeight() * cos + src.getWidth() * sin);
        BufferedImage rotated = new BufferedImage(newW, newH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = rotated.createGraphics();
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, newW, newH);
        AffineTransform at = new AffineTransform();
        at.translate((newW - src.getWidth()) / 2.0, (newH - src.getHeight()) / 2.0);
        at.rotate(radians, src.getWidth() / 2.0, src.getHeight() / 2.0);
        g2d.setTransform(at);
        g2d.drawImage(src, 0, 0, null);
        g2d.dispose();
        return rotated;
    }
}
