package com.kaucjuszGo.domain.receipt.ocr;

public record ReceiptLineItem(
        ItemCategory category,
        String rawLabel,
        int quantity,
        int totalAmountGrosze,
        boolean deposit
) {
    public enum ItemCategory {
        CAN,
        PET_BOTTLE,
        GLASS_BOTTLE,
        CRATE,
        BOTTLE,
        OTHER
    }

    public ReceiptLineItem {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (totalAmountGrosze < 0) {
            throw new IllegalArgumentException("totalAmountGrosze must not be negative");
        }
        category = category == null ? ItemCategory.OTHER : category;
        rawLabel = rawLabel == null ? "" : rawLabel.trim();
    }

    public String canonicalToken() {
        return category.name() + "_" + (deposit ? "DEP" : "NONDEP") + ":" + quantity + ":" + totalAmountGrosze;
    }
}
