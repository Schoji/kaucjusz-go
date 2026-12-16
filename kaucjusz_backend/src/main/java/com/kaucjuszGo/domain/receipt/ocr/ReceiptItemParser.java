package com.kaucjuszGo.domain.receipt.ocr;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem.ItemCategory;

@Component
public class ReceiptItemParser {

    private static final int MAX_REASONABLE_QUANTITY = 5_000;
    private static final int MAX_REASONABLE_AMOUNT_GROSZE = 999_999;
    private static final int MIN_NON_ZERO_UNIT_GROSZE = 10;

    // np. "82x Puszka ALU 41.00", "29 x Puszka 0.50z! 14,50zt", "ix But. bez kaucJi 0.10", "373% Butelka 189. 50"
    private static final Pattern ITEM_LINE_PATTERN =
            Pattern.compile("^[^A-Z0-9]{0,2}(?:[A-Z]\\s+)?(\\d{1,4}|[IL])\\s*[X%\u00D7*]\\s+(.+?)\\s*$");

    // Kwota na koncu wiersza (dopuszcza typowe artefakty OCR dla "zl": zt, z!, z}, 21)
    private static final Pattern TRAILING_AMOUNT_PATTERN =
            Pattern.compile("(?<!\\d)(\\d{1,5})\\s*[.,]\\s*(\\d{2})(?:\\s*(?:PLN|Z[LT!1})|I]|Z|2[1LI!T)]))?\\s*[^A-Z0-9]{0,2}$");

    // Wiersz podsumowania sztuk i kwoty (np. "3 24,00zt", "258 125.50", "63 31,50zt", "s 1 0.10")
    private static final Pattern SUMMARY_LINE_PATTERN =
            Pattern.compile("^[^A-Z0-9]{0,3}(?:[A-Z]\\s+)?(\\d{1,4})\\s+[^A-Z0-9]{0,2}(\\d{1,5})\\s*[.,]\\s*(\\d{2})(?:\\s*(?:PLN|Z[LT!1})|I]|Z|2[1LI!T)]))?\\s*[^A-Z0-9]{0,2}$");

    private static final Pattern POSTAL_CODE_PATTERN = Pattern.compile("\\b\\d{2}-\\d{3}\\b");
    private static final Pattern TRAILING_UNIT_PRICE_PATTERN =
            Pattern.compile("\\s+\\d+(?:[.,]\\d{1,3})?(?:\\s*(?:PLN|Z[LT!1})|I]|Z|2[1LI!T)]))?\\s*$");

    public record ParsedItemsResult(
            List<ReceiptLineItem> items,
            Integer printedTotalItemsCount,
            Integer printedSummaryAmountGrosze
    ) {
        public ParsedItemsResult {
            items = items == null ? List.of() : List.copyOf(items);
        }

        public static ParsedItemsResult empty() {
            return new ParsedItemsResult(List.of(), null, null);
        }
    }

    public ParsedItemsResult parse(String fullOcrText) {
        if (fullOcrText == null || fullOcrText.isBlank()) {
            return ParsedItemsResult.empty();
        }

        List<ReceiptLineItem> items = new ArrayList<>();
        Integer summaryCount = null;
        Integer summaryAmount = null;

        for (String rawLine : fullOcrText.split("\\R")) {
            String trimmed = rawLine.trim();
            if (trimmed.length() < 5) {
                continue;
            }
            String normalized = normalizeLine(trimmed);

            ReceiptLineItem item = tryParseItemLine(normalized);
            if (item != null) {
                items.add(item);
                continue;
            }

            if (summaryCount == null) {
                int[] summary = tryParseSummaryLine(normalized);
                if (summary != null) {
                    summaryCount = summary[0];
                    summaryAmount = summary[1];
                }
            }
        }

        return new ParsedItemsResult(items, summaryCount, summaryAmount);
    }

    /**
     * Sprawdza, czy ilosc sztuk i kwota pozycji zgadzaja sie ze standardowa stawka jednostkowa
     * (chroni np. przed OCR zamieniajacym "379x" na "373x" przy kwocie 189,50 zl).
     */
    public static boolean isQuantityConsistentWithAmount(ReceiptLineItem item) {
        if (item == null || item.quantity() <= 0 || item.totalAmountGrosze() < 0) {
            return false;
        }
        if (item.totalAmountGrosze() == 0) {
            return !item.deposit();
        }
        if (item.totalAmountGrosze() % item.quantity() != 0) {
            return false;
        }
        int unitGrosze = item.totalAmountGrosze() / item.quantity();
        return switch (item.category()) {
            case CRATE -> unitGrosze >= 100 && unitGrosze <= 5_000 && unitGrosze % 10 == 0;
            case GLASS_BOTTLE -> unitGrosze == 50 || unitGrosze == 100 || unitGrosze == 10;
            default -> item.deposit() ? (unitGrosze == 50 || unitGrosze == 100) : unitGrosze == 10;
        };
    }

    private static ReceiptLineItem tryParseItemLine(String normalized) {
        Matcher lineMatcher = ITEM_LINE_PATTERN.matcher(normalized);
        if (!lineMatcher.matches()) {
            return null;
        }

        String qtyToken = lineMatcher.group(1);
        int quantity = ("I".equals(qtyToken) || "L".equals(qtyToken)) ? 1 : Integer.parseInt(qtyToken);
        if (quantity <= 0 || quantity > MAX_REASONABLE_QUANTITY) {
            return null;
        }

        String rest = normalizeAmountDigits(lineMatcher.group(2));
        Matcher amountMatcher = TRAILING_AMOUNT_PATTERN.matcher(rest);
        if (!amountMatcher.find()) {
            return null;
        }

        int totalGrosze = toGrosze(amountMatcher.group(1), amountMatcher.group(2));
        if (totalGrosze < 0 || totalGrosze > MAX_REASONABLE_AMOUNT_GROSZE) {
            return null;
        }

        // Odrzuca uciete wiersze (gdzie na koncu zostala sama cena jednostkowa 0,50 zl przy ilosci 50)
        // oraz bledy OCR typu "0.00" -> "0.06"
        if (totalGrosze > 0 && totalGrosze < quantity * MIN_NON_ZERO_UNIT_GROSZE) {
            return null;
        }

        String labelPart = rest.substring(0, amountMatcher.start()).trim();
        labelPart = TRAILING_UNIT_PRICE_PATTERN.matcher(labelPart).replaceFirst("").trim();
        ItemCategory category = classifyCategory(labelPart);
        if (category == null) {
            return null;
        }

        boolean deposit = isDepositLabel(labelPart);
        return new ReceiptLineItem(category, labelPart, quantity, totalGrosze, deposit);
    }

    private static int[] tryParseSummaryLine(String normalized) {
        if (normalized.contains(":") || POSTAL_CODE_PATTERN.matcher(normalized).find()) {
            return null;
        }
        String digitsFixed = normalizeAmountDigits(normalized);
        Matcher matcher = SUMMARY_LINE_PATTERN.matcher(digitsFixed);
        if (!matcher.matches()) {
            return null;
        }

        int count = Integer.parseInt(matcher.group(1));
        int amountGrosze = toGrosze(matcher.group(2), matcher.group(3));
        if (count <= 0 || count > MAX_REASONABLE_QUANTITY
                || amountGrosze <= 0 || amountGrosze > MAX_REASONABLE_AMOUNT_GROSZE) {
            return null;
        }
        return new int[]{count, amountGrosze};
    }

    private static ItemCategory classifyCategory(String label) {
        if (label == null || label.length() < 3) {
            return null;
        }
        if (label.contains("SKRZYN") || label.contains("KRAT")) {
            return ItemCategory.CRATE;
        }
        if (label.contains("PUSZ")) {
            return ItemCategory.CAN;
        }
        if (label.contains("SZKL") || label.contains("GLASS")) {
            return ItemCategory.GLASS_BOTTLE;
        }
        if (label.contains("PET") || label.contains("PLAST")) {
            return ItemCategory.PET_BOTTLE;
        }
        if (label.contains("BUT") || label.contains("BULEL")) {
            return ItemCategory.BOTTLE;
        }
        return null;
    }

    private static boolean isDepositLabel(String label) {
        return !(label.contains("BEZ KAUC")
                || label.contains("BEZKAUC")
                || label.contains("N.KAUC")
                || label.contains("N KAUC")
                || label.contains("NIEKAUC")
                || label.contains("NONDEP"));
    }

    private static int toGrosze(String zlote, String grosze) {
        return Integer.parseInt(zlote) * 100 + Integer.parseInt(grosze);
    }

    private static String normalizeLine(String raw) {
        String ascii = Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('ł', 'l')
                .replace('Ł', 'L')
                .replace('\u00A0', ' ');
        return ascii.toUpperCase(Locale.ROOT).replaceAll("[ \\t]+", " ").trim();
    }

    private static String normalizeAmountDigits(String text) {
        String result = text.replaceAll("(?<=[\\d.,])O(?=[\\d.,\\s]|$)", "0");
        return result.replaceAll("(?<=^|[\\s:])O(?=[.,]\\d{2})", "0");
    }
}
