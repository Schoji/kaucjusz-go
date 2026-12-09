package com.kaucjuszGo.domain.receipt.parser;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

@Component
@Order(40)
public class LewiatanReceiptParser implements ReceiptParser {

    private static final DateTimeFormatter YYMMDD_FORMATTER = DateTimeFormatter.ofPattern("yyMMdd");

    /**
     * 26 cyfr:
     * - poz. 1-2: prefiks
     * - grupa 1 (poz. 3-7): numer sklepu (5 cyfr)
     * - poz. 8-10: 3 cyfry
     * - grupa 2 (poz. 11-16): data wydruku w formacie RRMMDD
     * - poz. 17-21: 5 cyfr
     * - grupa 3 (poz. 22-25): kwota w groszach (4 cyfry)
     * - poz. 26: cyfra koncowa
     */
    private static final Pattern LEWIATAN_BARCODE_PATTERN =
            Pattern.compile("^\\d{2}(\\d{5})\\d{3}(\\d{6})\\d{5}(\\d{4})\\d$");

    @Override
    public boolean supports(RawReceiptExtraction extraction) {
        if (extraction == null || !extraction.hasBarcode()) {
            return false;
        }
        String barcode = extraction.rawBarcode();
        if (barcode.length() != 26) {
            return false;
        }
        var matcher = LEWIATAN_BARCODE_PATTERN.matcher(barcode);
        return matcher.matches() && isValidDate(matcher.group(2));
    }

    @Override
    public ParsedReceipt parse(RawReceiptExtraction extraction) {
        String barcode = extraction.rawBarcode();
        var matcher = LEWIATAN_BARCODE_PATTERN.matcher(barcode);

        if (!matcher.matches() || !isValidDate(matcher.group(2))) {
            return new ParsedReceipt(
                    RetailOperator.LEWIATAN,
                    ReceiptScanStatus.DO_WERYFIKACJI,
                    barcode,
                    null,
                    null,
                    null
            );
        }

        String storeId = matcher.group(1);
        LocalDate printedDate = parseDate(matcher.group(2));
        int depositGrosze = Integer.parseInt(matcher.group(3));

        ReceiptScanStatus status = depositGrosze > 0
                ? ReceiptScanStatus.ZAAKCEPTOWANY
                : ReceiptScanStatus.ODRZUCONY;

        return new ParsedReceipt(
                RetailOperator.LEWIATAN,
                status,
                barcode,
                depositGrosze,
                0,
                depositGrosze,
                printedDate,
                null,
                null,
                storeId,
                null
        );
    }

    private static LocalDate parseDate(String yymmdd) {
        try {
            LocalDate parsed = LocalDate.parse(yymmdd, YYMMDD_FORMATTER);
            return parsed.format(YYMMDD_FORMATTER).equals(yymmdd) ? parsed : null;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static boolean isValidDate(String yymmdd) {
        return parseDate(yymmdd) != null;
    }
}
