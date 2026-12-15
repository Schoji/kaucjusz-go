package com.kaucjuszGo.domain.receipt;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Iterator;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import com.kaucjuszGo.core.exception.InvalidReceiptImageException;
import com.kaucjuszGo.domain.DetectedImageFormat;

@Component
public class ReceiptImageStorage {

    private static final int MIN_IMAGE_DIMENSION = 50;
    private static final int MAX_IMAGE_DIMENSION = 12_000;
    private static final long MAX_IMAGE_PIXELS = 64_000_000L;

    private static final byte[] JPEG_MAGIC = new byte[] {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
    };
    private static final byte[] PNG_MAGIC = new byte[] {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private final ReceiptScannerProperties properties;
    private final Clock clock;
    private final Path rootDir;

    ReceiptImageStorage(ReceiptScannerProperties properties) {
        this(properties, Clock.systemUTC());
    }

    @Autowired
    public ReceiptImageStorage(ReceiptScannerProperties properties, Clock clock) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");

        String storageDir = properties.getStorageDir();
        if (storageDir == null || storageDir.isBlank()) {
            throw new IllegalArgumentException("storageDir must not be blank");
        }
        this.rootDir = Path.of(storageDir).toAbsolutePath().normalize();
    }

    public String store(UUID scanId, MultipartFile file) {
        Objects.requireNonNull(scanId, "scanId must not be null");

        if (file == null || file.isEmpty()) {
            throw new InvalidReceiptImageException("Receipt image file must not be empty");
        }

        int maxBytes = properties.getMaxUploadSizeBytes();
        if (file.getSize() > maxBytes) {
            throw new InvalidReceiptImageException(
                    "Receipt image exceeds maximum allowed size of " + maxBytes + " bytes"
            );
        }

        byte[] imageBytes;
        try (InputStream inputStream = file.getInputStream()) {
            imageBytes = inputStream.readNBytes(maxBytes + 1);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read uploaded receipt image", e);
        }

        return store(scanId, imageBytes);
    }

    public String store(UUID scanId, byte[] imageBytes) {
        Objects.requireNonNull(scanId, "scanId must not be null");

        if (imageBytes == null || imageBytes.length == 0) {
            throw new InvalidReceiptImageException("Receipt image file must not be empty");
        }

        int maxBytes = properties.getMaxUploadSizeBytes();
        if (imageBytes.length > maxBytes) {
            throw new InvalidReceiptImageException(
                    "Receipt image exceeds maximum allowed size of " + maxBytes + " bytes"
            );
        }

        DetectedImageFormat format = detectFormat(imageBytes);
        validateDecodableImage(imageBytes, format);

        String relativePath = buildRelativePath(scanId, format);
        Path target = resolveSafePath(relativePath);
        writeAtomically(target, scanId, imageBytes);
        return relativePath;
    }

    public InputStream open(String relativePath) throws IOException {
        Path target = resolveSafePath(relativePath);
        return Files.newInputStream(target);
    }

    public boolean deleteIfExists(String relativePath) throws IOException {
        if (relativePath == null || relativePath.isBlank()) {
            return false;
        }
        Path target = resolveSafePath(relativePath);
        return Files.deleteIfExists(target);
    }

    private DetectedImageFormat detectFormat(byte[] bytes) {
        if (startsWith(bytes, JPEG_MAGIC)) {
            return DetectedImageFormat.JPEG;
        }
        if (startsWith(bytes, PNG_MAGIC)) {
            return DetectedImageFormat.PNG;
        }
        throw new InvalidReceiptImageException("Unsupported image format: only JPEG and PNG are allowed");
    }

    private void validateDecodableImage(byte[] bytes, DetectedImageFormat expectedFormat) {
        try (ImageInputStream iis = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (iis == null) {
                throw new InvalidReceiptImageException("Unable to read receipt image stream");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (!readers.hasNext()) {
                throw new InvalidReceiptImageException("Unsupported or corrupted receipt image");
            }

            ImageReader reader = readers.next();
            try {
                reader.setInput(iis, true, true);

                if (!expectedFormat.matchesImageIoFormat(reader.getFormatName())) {
                    throw new InvalidReceiptImageException("Image format header does not match image content");
                }

                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < MIN_IMAGE_DIMENSION || height < MIN_IMAGE_DIMENSION) {
                    throw new InvalidReceiptImageException(
                            "Receipt image dimensions are too small: " + width + "x" + height
                    );
                }
                if (width > MAX_IMAGE_DIMENSION
                        || height > MAX_IMAGE_DIMENSION
                        || (long) width * height > MAX_IMAGE_PIXELS) {
                    throw new InvalidReceiptImageException(
                            "Receipt image dimensions exceed allowed limits: " + width + "x" + height
                    );
                }

                BufferedImage decoded = reader.read(0);
                if (decoded == null) {
                    throw new InvalidReceiptImageException("Receipt image could not be decoded");
                }
            } finally {
                reader.dispose();
            }
        } catch (InvalidReceiptImageException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new InvalidReceiptImageException("Corrupted or unreadable receipt image", e);
        }
    }

    private String buildRelativePath(UUID scanId, DetectedImageFormat format) {
        LocalDate today = LocalDate.now(clock);
        return String.format(
                Locale.ROOT,
                "%04d/%02d/%02d/%s%s",
                today.getYear(),
                today.getMonthValue(),
                today.getDayOfMonth(),
                scanId,
                format.extension()
        );
    }

    private Path resolveSafePath(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new IllegalArgumentException("relativePath must not be blank");
        }
        if (relativePath.indexOf('\0') >= 0 || relativePath.indexOf('\\') >= 0) {
            throw new IllegalArgumentException("Invalid receipt image path");
        }

        final Path candidate;
        try {
            candidate = Path.of(relativePath);
        } catch (InvalidPathException e) {
            throw new IllegalArgumentException("Invalid receipt image path", e);
        }

        if (candidate.isAbsolute()) {
            throw new IllegalArgumentException("Receipt image path must be relative");
        }

        Path resolved = rootDir.resolve(candidate).normalize();
        if (!resolved.startsWith(rootDir) || resolved.equals(rootDir)) {
            throw new IllegalArgumentException("Receipt image path escapes storage root");
        }
        return resolved;
    }

    private void writeAtomically(Path target, UUID scanId, byte[] imageBytes) {
        Path tempFile = null;
        try {
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (Files.exists(target)) {
                throw new FileAlreadyExistsException(target.toString());
            }

            tempFile = Files.createTempFile(parent, scanId + "-", ".tmp");
            Files.write(tempFile, imageBytes);

            try {
                Files.move(tempFile, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tempFile, target);
            }
            tempFile = null;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store receipt image", e);
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
