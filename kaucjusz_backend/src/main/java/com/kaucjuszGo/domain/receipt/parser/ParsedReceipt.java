package com.kaucjuszGo.domain.receipt.parser;

import java.time.LocalDate;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.RetailOperator;

public record ParsedReceipt(
        RetailOperator operator,
        ReceiptScanStatus status,
        String rawBarcode,
        Integer depositAmountGrosze,
        Integer nonDepositAmountGrosze,
        Integer totalAmountGrosze,
        LocalDate printedDate,
        LocalDate validUntilDate,
        String machineId,
        String storeId,
        String voucherNumber
) {
    public ParsedReceipt(
            RetailOperator operator,
            ReceiptScanStatus status,
            String rawBarcode,
            Integer depositAmountGrosze,
            Integer nonDepositAmountGrosze,
            Integer totalAmountGrosze
    ) {
        this(operator, status, rawBarcode, depositAmountGrosze, nonDepositAmountGrosze, totalAmountGrosze,
                null, null, null, null, null);
    }

    public ParsedReceipt withStatus(ReceiptScanStatus newStatus) {
        return new ParsedReceipt(
                operator,
                newStatus,
                rawBarcode,
                depositAmountGrosze,
                nonDepositAmountGrosze,
                totalAmountGrosze,
                printedDate,
                validUntilDate,
                machineId,
                storeId,
                voucherNumber
        );
    }

    public ParsedReceipt mergeMetadata(
            LocalDate fallbackPrintedDate,
            LocalDate fallbackValidUntilDate,
            String fallbackMachineId,
            String fallbackStoreId,
            String fallbackVoucherNumber
    ) {
        return new ParsedReceipt(
                operator,
                status,
                rawBarcode,
                depositAmountGrosze,
                nonDepositAmountGrosze,
                totalAmountGrosze,
                printedDate != null ? printedDate : fallbackPrintedDate,
                validUntilDate != null ? validUntilDate : fallbackValidUntilDate,
                machineId != null ? machineId : fallbackMachineId,
                storeId != null ? storeId : fallbackStoreId,
                voucherNumber != null ? voucherNumber : fallbackVoucherNumber
        );
    }
}

