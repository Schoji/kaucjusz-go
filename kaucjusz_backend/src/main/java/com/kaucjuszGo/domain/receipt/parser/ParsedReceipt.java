package com.kaucjuszGo.domain.receipt.parser;

import java.time.LocalDate;
import java.util.List;

import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.RetailOperator;
import com.kaucjuszGo.domain.receipt.ocr.ReceiptLineItem;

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
        String voucherNumber,
        List<ReceiptLineItem> items,
        Integer totalItemsCount
) {
    public ParsedReceipt {
        items = items == null ? List.of() : List.copyOf(items);
    }

    public ParsedReceipt(
            RetailOperator operator,
            ReceiptScanStatus status,
            String rawBarcode,
            Integer depositAmountGrosze,
            Integer nonDepositAmountGrosze,
            Integer totalAmountGrosze
    ) {
        this(operator, status, rawBarcode, depositAmountGrosze, nonDepositAmountGrosze, totalAmountGrosze,
                null, null, null, null, null, List.of(), null);
    }

    public ParsedReceipt(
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
        this(operator, status, rawBarcode, depositAmountGrosze, nonDepositAmountGrosze, totalAmountGrosze,
                printedDate, validUntilDate, machineId, storeId, voucherNumber, List.of(), null);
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
                voucherNumber,
                items,
                totalItemsCount
        );
    }

    public ParsedReceipt withItems(List<ReceiptLineItem> newItems, Integer newTotalItemsCount) {
        return new ParsedReceipt(
                operator,
                status,
                rawBarcode,
                depositAmountGrosze,
                nonDepositAmountGrosze,
                totalAmountGrosze,
                printedDate,
                validUntilDate,
                machineId,
                storeId,
                voucherNumber,
                newItems,
                newTotalItemsCount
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
                voucherNumber != null ? voucherNumber : fallbackVoucherNumber,
                items,
                totalItemsCount
        );
    }
}

