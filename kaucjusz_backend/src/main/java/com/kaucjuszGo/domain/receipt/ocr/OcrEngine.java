package com.kaucjuszGo.domain.receipt.ocr;

import java.awt.image.BufferedImage;
import java.util.Optional;

public interface OcrEngine {

    Optional<String> recognizeText(BufferedImage image);

    default Optional<String> recognizeFullText(BufferedImage image) {
        return recognizeText(image);
    }
}
