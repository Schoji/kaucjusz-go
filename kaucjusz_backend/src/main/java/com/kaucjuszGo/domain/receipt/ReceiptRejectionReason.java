package com.kaucjuszGo.domain.receipt;

public enum ReceiptRejectionReason {
    DUPLICATE_RECEIPT,
    UNREADABLE_BARCODE,
    ZERO_DEPOSIT,
    VALIDATION_FAILED,
    PROCESSING_ERROR
}