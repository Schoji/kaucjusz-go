package com.kaucjuszGo.domain.receipt.reader;

public record BarcodeBounds(
        int minX,
        int maxX,
        int centerY,
        int rotationDegrees,
        boolean upsideDown
) {
    public int width() {
        return Math.max(0, maxX - minX);
    }
}
