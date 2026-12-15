package com.kaucjuszGo.domain.receipt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import com.kaucjuszGo.core.exception.InvalidReceiptImageException;

class ReceiptImageStorageTest {

    @TempDir
    Path tempDir;

    private ReceiptScannerProperties properties;
    private ReceiptImageStorage storage;

    @BeforeEach
    void setUp() {
        properties = new ReceiptScannerProperties();
        properties.setStorageDir(tempDir.toString());
        properties.setMaxUploadSizeBytes(10 * 1024 * 1024);

        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-15T12:00:00Z"), ZoneOffset.UTC);
        storage = new ReceiptImageStorage(properties, fixedClock);
    }

    @Test
    void shouldStoreAndOpenValidJpegImage() throws Exception {
        UUID scanId = UUID.randomUUID();
        byte[] jpegBytes = createImageBytes(120, 80, "jpg");
        var file = new MockMultipartFile("image", "../../evil.jpg", "image/jpeg", jpegBytes);

        String relativePath = storage.store(scanId, file);

        assertEquals("2026/12/15/" + scanId + ".jpg", relativePath);
        assertTrue(Files.exists(tempDir.resolve(relativePath)));

        try (InputStream opened = storage.open(relativePath)) {
            assertArrayEquals(jpegBytes, opened.readAllBytes());
        }
    }

    @Test
    void shouldStoreAndOpenValidPngImage() throws Exception {
        UUID scanId = UUID.randomUUID();
        byte[] pngBytes = createImageBytes(100, 100, "png");
        var file = new MockMultipartFile("image", "receipt.png", "image/png", pngBytes);

        String relativePath = storage.store(scanId, file);

        assertEquals("2026/12/15/" + scanId + ".png", relativePath);
        try (InputStream opened = storage.open(relativePath)) {
            assertArrayEquals(pngBytes, opened.readAllBytes());
        }
    }

    @Test
    void shouldRejectEmptyFile() {
        UUID scanId = UUID.randomUUID();
        var emptyFile = new MockMultipartFile("image", "empty.jpg", "image/jpeg", new byte[0]);

        assertThrows(InvalidReceiptImageException.class, () -> storage.store(scanId, emptyFile));
    }

    @Test
    void shouldRejectFileExceedingMaxUploadSize() throws Exception {
        properties.setMaxUploadSizeBytes(100);
        UUID scanId = UUID.randomUUID();
        byte[] pngBytes = createImageBytes(100, 100, "png");
        var file = new MockMultipartFile("image", "big.png", "image/png", pngBytes);

        assertThrows(InvalidReceiptImageException.class, () -> storage.store(scanId, file));
    }

    @Test
    void shouldRejectTextFileDisguisedAsJpeg() {
        UUID scanId = UUID.randomUUID();
        byte[] textBytes = "not actually an image".getBytes(StandardCharsets.UTF_8);
        var fakeFile = new MockMultipartFile("image", "fake.jpg", "image/jpeg", textBytes);

        assertThrows(InvalidReceiptImageException.class, () -> storage.store(scanId, fakeFile));
    }

    @Test
    void shouldRejectCorruptedImageWithValidJpegMagicBytes() {
        UUID scanId = UUID.randomUUID();
        byte[] corrupted = new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x01, 0x02, 0x03, 0x04
        };

        assertThrows(InvalidReceiptImageException.class, () -> storage.store(scanId, corrupted));
    }

    @Test
    void shouldRejectImageSmallerThanMinimumDimensions() throws Exception {
        UUID scanId = UUID.randomUUID();
        byte[] tinyPng = createImageBytes(10, 10, "png");

        assertThrows(InvalidReceiptImageException.class, () -> storage.store(scanId, tinyPng));
    }

    @Test
    void shouldRejectPathTraversalAttempts() {
        assertThrows(IllegalArgumentException.class, () -> storage.open("../secret.txt"));
        assertThrows(IllegalArgumentException.class, () -> storage.open("2026/../../secret.txt"));
        assertThrows(IllegalArgumentException.class, () -> storage.open("2026\\12\\15\\file.jpg"));
        assertThrows(IllegalArgumentException.class, () -> storage.deleteIfExists("../secret.txt"));
        assertThrows(IllegalArgumentException.class, () -> storage.open(tempDir.resolve("a.jpg").toString()));
    }

    @Test
    void shouldDeleteExistingImageAndReturnFalseWhenAlreadyDeleted() throws Exception {
        UUID scanId = UUID.randomUUID();
        byte[] pngBytes = createImageBytes(80, 80, "png");
        String relativePath = storage.store(scanId, pngBytes);

        assertTrue(storage.deleteIfExists(relativePath));
        assertFalse(Files.exists(tempDir.resolve(relativePath)));
        assertFalse(storage.deleteIfExists(relativePath));
        assertFalse(storage.deleteIfExists(null));
        assertFalse(storage.deleteIfExists("   "));
    }

    private static byte[] createImageBytes(int width, int height, String format) throws Exception {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2d = image.createGraphics();
        g2d.setColor(Color.WHITE);
        g2d.fillRect(0, 0, width, height);
        g2d.setColor(Color.BLACK);
        g2d.drawRect(5, 5, Math.max(1, width - 10), Math.max(1, height - 10));
        g2d.dispose();

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, baos));
        return baos.toByteArray();
    }
}
