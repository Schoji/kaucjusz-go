package com.kaucjuszGo.domain.receipt.ocr;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

@Component
public class OcrAmountParser {

    /**
     * Dopasowuje kwote z dwoma cyframi po przecinku lub kropce (np. "190.20", "18,00", "11.50").
     * Negative lookahead/lookbehind odrzuca fragmenty dat typu "09.10.2026".
     */
    private static final Pattern AMOUNT_PATTERN =
            Pattern.compile("(?<!\\d\\.)(?<!\\d)(\\d{1,5})\\s*[.,]\\s*(\\d{2})(?!\\s*[.,]\\d)(?!\\d)");

    public Optional<Integer> parseAmountGrosze(String rawOcrText) {
        if (rawOcrText == null || rawOcrText.isBlank()) {
            return Optional.empty();
        }

        String normalized = normalizeOcrDigits(rawOcrText);
        Matcher matcher = AMOUNT_PATTERN.matcher(normalized);

        Integer matchedGrosze = null;
        while (matcher.find()) {
            int zlote = Integer.parseInt(matcher.group(1));
            int grosze = Integer.parseInt(matcher.group(2));
            matchedGrosze = zlote * 100 + grosze;
        }
        return Optional.ofNullable(matchedGrosze);
    }

    /**
     * Naprawia najczestsze pomylki OCR w zapisie kwot (np. 'O' -> '0' przy cyfrach/separatorze).
     */
    private static String normalizeOcrDigits(String text) {
        String result = text.replace('\u00A0', ' ');
        result = result.replaceAll("(?<=[\\d.,])[Oo](?=[\\d.,\\s]|$)", "0");
        result = result.replaceAll("(?<=[\\d.,])[Oo](?=[\\d.,])", "0");
        result = result.replaceAll("(?<=^|[\\s:])[Oo](?=[.,]\\d{2})", "0");
        return result;
    }
}
