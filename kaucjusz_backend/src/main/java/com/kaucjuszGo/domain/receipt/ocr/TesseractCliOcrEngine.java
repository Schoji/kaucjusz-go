package com.kaucjuszGo.domain.receipt.ocr;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScannerProperties;

@Component
public class TesseractCliOcrEngine implements OcrEngine {

    private static final Logger log = LoggerFactory.getLogger(TesseractCliOcrEngine.class);
    private static final String[] PSM_MODES = {"6", "11", "7"};
    private static final String WINDOWS_DEFAULT_PATH = "C:\\Program Files\\Tesseract-OCR\\tesseract.exe";
    private static final long TIMEOUT_SECONDS = 8L;

    private final ReceiptScannerProperties properties;
    private final OcrAmountParser amountParser;

    public TesseractCliOcrEngine(ReceiptScannerProperties properties, OcrAmountParser amountParser) {
        this.properties = properties;
        this.amountParser = amountParser;
    }

    @Override
    public Optional<String> recognizeFullText(BufferedImage image) {
        if (image == null || !properties.isOcrEnabled()) {
            return Optional.empty();
        }

        byte[] pngBytes = encodePng(image);
        if (pngBytes == null) {
            return Optional.empty();
        }

        String command = resolveTesseractCommand();
        Optional<String> blockResult = runTesseract(command, pngBytes, "6", true);
        if (blockResult.isPresent()) {
            return blockResult;
        }
        return runTesseract(command, pngBytes, "3", true);
    }

    @Override
    public Optional<String> recognizeText(BufferedImage image) {
        if (image == null || !properties.isOcrEnabled()) {
            return Optional.empty();
        }

        byte[] pngBytes = encodePng(image);
        if (pngBytes == null) {
            return Optional.empty();
        }

        String command = resolveTesseractCommand();
        String bestRawText = null;

        for (String psm : PSM_MODES) {
            Optional<String> output = runTesseract(command, pngBytes, psm, false);
            if (output.isPresent() && !output.get().isBlank()) {
                String text = output.get().trim();
                if (bestRawText == null) {
                    bestRawText = text;
                }
                if (amountParser.parseAmountGrosze(text).isPresent()) {
                    log.debug("Tesseract OCR succeeded [psm={}]: {}", psm, text);
                    return Optional.of(text);
                }
            }
        }

        return Optional.ofNullable(bestRawText);
    }

    private byte[] encodePng(BufferedImage image) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(image, "png", baos);
            return baos.toByteArray();
        } catch (IOException e) {
            log.warn("Failed to encode OCR region as PNG", e);
            return null;
        }
    }

    private Optional<String> runTesseract(String command, byte[] pngBytes, String psm, boolean preserveNewlines) {
        ProcessBuilder pb = new ProcessBuilder(
                command,
                "stdin",
                "stdout",
                "--psm", psm,
                "-l", "eng"
        );
        pb.redirectErrorStream(false);

        try {
            Process process = pb.start();
            try (var stdin = process.getOutputStream()) {
                stdin.write(pngBytes);
                stdin.flush();
            }

            byte[] stdoutBytes = process.getInputStream().readAllBytes();
            boolean finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                log.warn("Tesseract process timed out after {}s [psm={}]", TIMEOUT_SECONDS, psm);
                return Optional.empty();
            }

            if (process.exitValue() != 0) {
                return Optional.empty();
            }

            String raw = new String(stdoutBytes, StandardCharsets.UTF_8);
            String text = preserveNewlines
                    ? raw.replace("\r\n", "\n").replaceAll("[ \\t]+", " ").trim()
                    : raw.replaceAll("\\s+", " ").trim();
            return text.isEmpty() ? Optional.empty() : Optional.of(text);
        } catch (IOException e) {
            log.warn("Tesseract CLI not available (command='{}'): {}", command, e.getMessage());
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    private String resolveTesseractCommand() {
        String configured = properties.getTesseractCommand();
        if (configured != null && !configured.isBlank() && !"tesseract".equalsIgnoreCase(configured.trim())) {
            return configured.trim();
        }
        if (Files.exists(Path.of(WINDOWS_DEFAULT_PATH))) {
            return WINDOWS_DEFAULT_PATH;
        }
        return "tesseract";
    }
}
