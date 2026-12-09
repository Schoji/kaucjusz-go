package com.kaucjuszGo.domain.receipt.parser;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;

@Component
@Order(45)
public class KauflandReceiptParser implements ReceiptParser {

    private static final String KAUFLAND_PREFIX = "96704849041840";

    @Override
    public boolean supports(RawReceiptExtraction extraction) {
        if (extraction == null || !extraction.hasBarcode()) {
            return false;
        }
        String barcode = extraction.rawBarcode();
        return barcode.length() == 28 && barcode.startsWith(KAUFLAND_PREFIX);
    }

    @Override
    public ParsedReceipt parse(RawReceiptExtraction extraction) {
        String barcode = extraction.rawBarcode();

        // Kod kreskowy Kauflandu nie zawiera kwoty — pobieramy ja z OCR czarnego paska nad kodem
        if (!extraction.hasOcrAmount()) {
            return new ParsedReceipt(
                    RetailOperator.KAUFLAND,
                    ReceiptScanStatus.DO_WERYFIKACJI,
                    barcode,
                    null,
                    null,
                    null
            );
        }

        int ocrAmountGrosze = extraction.ocrAmountGrosze();
        ReceiptScanStatus status = ocrAmountGrosze > 0
                ? ReceiptScanStatus.ZAAKCEPTOWANY
                : ReceiptScanStatus.ODRZUCONY;

        return new ParsedReceipt(
                RetailOperator.KAUFLAND,
                status,
                barcode,
                ocrAmountGrosze,
                0,
                ocrAmountGrosze
        );
    }
}
