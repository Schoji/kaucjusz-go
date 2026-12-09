package com.kaucjuszGo.domain.receipt.ocr;

import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.RetailOperator;

@Component
public class ReceiptMetadataExtractor {

    private static final int MIN_VALID_YEAR = 2020;
    private static final int MAX_VALID_YEAR = 2035;

    private static final Pattern ISO_DATE_PATTERN =
            Pattern.compile("\\b(20\\d{2})\\s*-\\s*(\\d{2})\\s*-\\s*(\\d{2})\\b");

    private static final Pattern DOTTED_DATE_PATTERN =
            Pattern.compile("\\b(\\d{2})\\s*\\.\\s*(\\d{2})\\s*\\.\\s*(20\\d{2})\\b");

    private static final Pattern POLISH_MONTH_DATE_PATTERN =
            Pattern.compile("\\b(\\d{2})[^A-Z0-9]{1,3}([A-Z0-9]{3})[^A-Z0-9]{0,3}(20)\\s*(\\d{2})\\b");

    private static final Pattern TOMRA_MACHINE_PATTERN =
            Pattern.compile("\\bTO(?:M|N)RA\\s+(\\d{1,4})\\b");

    private static final Pattern RVM_MACHINE_PATTERN =
            Pattern.compile("\\bRVM\\s+SYSTEMS\\D{0,15}(\\d{6,15})\\b");

    private static final Pattern KAUFLAND_BON_PATTERN =
            Pattern.compile("\\bBON\\s*[:#]?\\s*(\\d{3,10})\\b");

    private static final Pattern LIDL_SERIAL_PATTERN =
            Pattern.compile("\\b(\\d{6}-\\d{8}-\\d{5}-\\d{2})\\b");

    private static final Map<String, Integer> POLISH_MONTHS = Map.ofEntries(
            Map.entry("STY", 1),
            Map.entry("LUT", 2),
            Map.entry("MAR", 3),
            Map.entry("KWI", 4),
            Map.entry("MAJ", 5),
            Map.entry("CZE", 6),
            Map.entry("LIP", 7),
            Map.entry("SIE", 8),
            Map.entry("WRZ", 9),
            Map.entry("PAZ", 10),
            Map.entry("PA2", 10),
            Map.entry("LIS", 11),
            Map.entry("GRU", 12)
    );

    public record ExtractedReceiptMetadata(
            RetailOperator detectedOperator,
            LocalDate printedDate,
            LocalDate validUntilDate,
            String machineId,
            String storeId,
            String voucherNumber
    ) {
        public static ExtractedReceiptMetadata empty() {
            return new ExtractedReceiptMetadata(null, null, null, null, null, null);
        }
    }

    public ExtractedReceiptMetadata extract(String fullOcrText) {
        if (fullOcrText == null || fullOcrText.isBlank()) {
            return ExtractedReceiptMetadata.empty();
        }

        String normalized = normalizeForMatching(fullOcrText);
        RetailOperator detectedOperator = detectOperator(normalized);
        DatePair dates = extractDates(normalized);
        String machineId = extractMachineId(normalized);
        String voucherNumber = extractVoucherNumber(normalized);

        return new ExtractedReceiptMetadata(
                detectedOperator,
                dates.printedDate(),
                dates.validUntilDate(),
                machineId,
                null,
                voucherNumber
        );
    }

    private static RetailOperator detectOperator(String normalized) {
        Set<RetailOperator> matches = EnumSet.noneOf(RetailOperator.class);

        if (normalized.contains("LIDL")
                || normalized.contains("TARNOWO PODG")
                || normalized.contains("7811897358")) {
            matches.add(RetailOperator.LIDL);
        }
        if (normalized.contains("BIEDRONK")
                || normalized.contains("JERONIMO MARTINS")
                || normalized.contains("RECYKLOMAT")
                || normalized.contains("ZNIWNA")) {
            matches.add(RetailOperator.BIEDRONKA);
        }
        if (normalized.contains("KAUFLAND")
                || normalized.contains("8992367273")) {
            matches.add(RetailOperator.KAUFLAND);
        }
        if (normalized.contains("DINO POLSKA")
                || normalized.contains("MARKETDINO")
                || normalized.contains("KROTOSZYN")) {
            matches.add(RetailOperator.DINO);
        }
        if (normalized.contains("STOKROTKA")) {
            matches.add(RetailOperator.STOKROTKA);
        }
        if (normalized.contains("LEWIATAN")) {
            matches.add(RetailOperator.LEWIATAN);
        }

        return matches.size() == 1 ? matches.iterator().next() : null;
    }

    private record DatePair(LocalDate printedDate, LocalDate validUntilDate) {
    }

    private record DatedMatch(LocalDate date, int startIndex) {
    }

    private static DatePair extractDates(String normalized) {
        List<DatedMatch> found = new ArrayList<>();

        Matcher iso = ISO_DATE_PATTERN.matcher(normalized);
        while (iso.find()) {
            LocalDate date = safeDate(
                    Integer.parseInt(iso.group(1)),
                    Integer.parseInt(iso.group(2)),
                    Integer.parseInt(iso.group(3))
            );
            if (date != null) {
                found.add(new DatedMatch(date, iso.start()));
            }
        }

        Matcher dotted = DOTTED_DATE_PATTERN.matcher(normalized);
        while (dotted.find()) {
            LocalDate date = safeDate(
                    Integer.parseInt(dotted.group(3)),
                    Integer.parseInt(dotted.group(2)),
                    Integer.parseInt(dotted.group(1))
            );
            if (date != null) {
                found.add(new DatedMatch(date, dotted.start()));
            }
        }

        Matcher polish = POLISH_MONTH_DATE_PATTERN.matcher(normalized);
        while (polish.find()) {
            Integer month = POLISH_MONTHS.get(polish.group(2));
            if (month != null) {
                int year = Integer.parseInt(polish.group(3) + polish.group(4));
                LocalDate date = safeDate(
                        year,
                        month,
                        Integer.parseInt(polish.group(1))
                );
                if (date != null) {
                    found.add(new DatedMatch(date, polish.start()));
                }
            }
        }

        if (found.isEmpty()) {
            return new DatePair(null, null);
        }

        LocalDate printedDate = null;
        LocalDate validUntilDate = null;

        for (DatedMatch match : found) {
            int ctxStart = Math.max(0, match.startIndex() - 45);
            String contextBefore = normalized.substring(ctxStart, match.startIndex());
            if (isValidityContext(contextBefore) && validUntilDate == null) {
                validUntilDate = match.date();
            } else if (isPrintContext(contextBefore) && printedDate == null) {
                printedDate = match.date();
            }
        }

        List<LocalDate> distinctSorted = found.stream()
                .map(DatedMatch::date)
                .distinct()
                .sorted(Comparator.naturalOrder())
                .toList();

        if (printedDate == null && validUntilDate == null) {
            printedDate = distinctSorted.get(0);
            if (distinctSorted.size() >= 2) {
                LocalDate latest = distinctSorted.get(distinctSorted.size() - 1);
                if (latest.isAfter(printedDate.plusDays(20))) {
                    validUntilDate = latest;
                }
            }
        } else if (printedDate == null && distinctSorted.size() >= 2) {
            for (LocalDate candidate : distinctSorted) {
                if (!candidate.equals(validUntilDate) && candidate.isBefore(validUntilDate)) {
                    printedDate = candidate;
                    break;
                }
            }
        } else if (validUntilDate == null && printedDate != null && distinctSorted.size() >= 2) {
            for (LocalDate candidate : distinctSorted) {
                if (candidate.isAfter(printedDate.plusDays(20))) {
                    validUntilDate = candidate;
                }
            }
        }

        return new DatePair(printedDate, validUntilDate);
    }

    private static boolean isValidityContext(String contextBefore) {
        return contextBefore.contains("DO DNIA")
                || contextBefore.contains("WYKORZYSTANIA")
                || contextBefore.contains("WAZNY DO")
                || contextBefore.contains("WAZNOSCI");
    }

    private static boolean isPrintContext(String contextBefore) {
        return contextBefore.contains("WYDRUKU")
                || contextBefore.contains("DATA");
    }

    private static String extractMachineId(String normalized) {
        Matcher tomra = TOMRA_MACHINE_PATTERN.matcher(normalized);
        if (tomra.find()) {
            return "TOMRA-" + tomra.group(1);
        }

        Matcher rvm = RVM_MACHINE_PATTERN.matcher(normalized);
        if (rvm.find()) {
            return "RVM-" + rvm.group(1);
        }

        return null;
    }

    private static String extractVoucherNumber(String normalized) {
        Matcher bon = KAUFLAND_BON_PATTERN.matcher(normalized);
        if (bon.find()) {
            return bon.group(1);
        }

        Matcher lidlSerial = LIDL_SERIAL_PATTERN.matcher(normalized);
        if (lidlSerial.find()) {
            return lidlSerial.group(1);
        }

        return null;
    }

    private static LocalDate safeDate(int year, int month, int day) {
        if (year < MIN_VALID_YEAR || year > MAX_VALID_YEAR) {
            return null;
        }
        try {
            return LocalDate.of(year, month, day);
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static String normalizeForMatching(String raw) {
        String ascii = Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('ł', 'l')
                .replace('Ł', 'L');
        return ascii.toUpperCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}
