package com.kaucjuszGo.domain.receipt;

public enum ReceiptScanStatus {
    ZAAKCEPTOWANY,
    DO_WERYFIKACJI,
    ODRZUCONY,
    OCZEKUJACY,
    PRZETWARZANY;

    public boolean blocksDuplicateBarcode() {
        return this == ZAAKCEPTOWANY || this == DO_WERYFIKACJI;
    }
}

