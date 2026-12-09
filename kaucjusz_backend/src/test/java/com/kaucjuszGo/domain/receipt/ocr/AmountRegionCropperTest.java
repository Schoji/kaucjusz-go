package com.kaucjuszGo.domain.receipt.ocr;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.kaucjuszGo.domain.receipt.reader.BarcodeOnlyReceiptReader;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

class AmountRegionCropperTest {

    private final BarcodeOnlyReceiptReader reader = new BarcodeOnlyReceiptReader();
    private final AmountRegionCropper cropper = new AmountRegionCropper();

    @Test
    void shouldDetectAndInvertDarkBannerLikeLidlOrBiedronka() throws Exception {
        BufferedImage receipt = createSyntheticReceipt("201000702189501691150423", "PLN 190.20", true);
        RawReceiptExtraction extraction = decode(receipt);

        assertNotNull(extraction.barcodeBounds());

        AmountRegionCropper.PreparedOcrRegion prepared =
                cropper.cropAndPrepareAboveBarcode(receipt, extraction.barcodeBounds());

        assertNotNull(prepared);
        assertTrue(prepared.invertedBannerDetected());
        assertTrue(prepared.averageLuminance() < 128.0);
        assertTrue(prepared.image().getWidth() > 100);
        assertTrue(prepared.image().getHeight() > 20);
    }

    @Test
    void shouldKeepLightBackgroundWithoutInvertingLikeLewiatan() throws Exception {
        BufferedImage receipt = createSyntheticReceipt("34112057802610090758931509", "63    31,50zl", false);
        RawReceiptExtraction extraction = decode(receipt);

        assertNotNull(extraction.barcodeBounds());

        AmountRegionCropper.PreparedOcrRegion prepared =
                cropper.cropAndPrepareAboveBarcode(receipt, extraction.barcodeBounds());

        assertNotNull(prepared);
        assertFalse(prepared.invertedBannerDetected());
        assertTrue(prepared.averageLuminance() >= 128.0);
    }

    @Test
    void shouldFineDeskewTiltedBarcodeBeforeCropping() throws Exception {
        BufferedImage receipt = createSyntheticReceipt("9866109025441179223250902706", "PLN 27.00", true);
        BufferedImage tilted = BarcodeOnlyReceiptReader.rotateImage(receipt, -12);
        RawReceiptExtraction extraction = decode(tilted);

        assertNotNull(extraction.barcodeBounds());

        AmountRegionCropper.AlignedBarcodeCrop alignedCrop =
                cropper.locateAndCropAboveBarcode(tilted, extraction.barcodeBounds());

        assertNotNull(alignedCrop);
        assertTrue(alignedCrop.rawCrop().getWidth() > 100);
        assertTrue(alignedCrop.rawCrop().getHeight() > 20);
        // Albo ZXing trafil dokladnie w kat, albo deskew doprostowal resztke przechyłu
        double totalRotation = extraction.barcodeBounds().rotationDegrees() + alignedCrop.appliedDeskewDegrees();
        assertTrue(Math.abs(totalRotation - 12.0) < 4.0, "Expected total rotation ~12 deg, got " + totalRotation);
    }

    private RawReceiptExtraction decode(BufferedImage image) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return reader.extract(new ByteArrayInputStream(out.toByteArray()));
    }

    private static BufferedImage createSyntheticReceipt(String code, String bannerText, boolean darkBanner)
            throws Exception {
        BitMatrix matrix = new MultiFormatWriter().encode(code, BarcodeFormat.CODE_128, 520, 120);
        BufferedImage barcodeImg = MatrixToImageWriter.toBufferedImage(matrix);

        BufferedImage receipt = new BufferedImage(640, 420, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = receipt.createGraphics();
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, 640, 420);

        if (darkBanner) {
            g2d.setColor(Color.BLACK);
            g2d.fillRect(60, 70, 520, 90);
            g2d.setColor(Color.WHITE);
        } else {
            g2d.setColor(Color.BLACK);
        }
        g2d.setFont(new Font(Font.MONOSPACED, Font.BOLD, 42));
        g2d.drawString(bannerText, 120, 130);

        g2d.drawImage(barcodeImg, 60, 175, null);
        g2d.dispose();
        return receipt;
    }
}
