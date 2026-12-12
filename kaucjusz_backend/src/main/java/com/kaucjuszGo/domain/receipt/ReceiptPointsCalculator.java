package com.kaucjuszGo.domain.receipt;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

import org.springframework.stereotype.Component;

@Component
public class ReceiptPointsCalculator {

    private final ReceiptScannerProperties properties;

    public ReceiptPointsCalculator(ReceiptScannerProperties properties) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    public int calculatePoints(Integer depositAmountGrosze, boolean fallbackMode) {
        double multiplier = fallbackMode ? properties.getFallbackRewardMultiplier() : 1.0;
        return calculatePoints(depositAmountGrosze, multiplier);
    }

    public int calculatePoints(Integer depositAmountGrosze, double rewardMultiplier) {
        if (depositAmountGrosze == null || depositAmountGrosze <= 0) {
            return 0;
        }
        if (Double.isNaN(rewardMultiplier) || rewardMultiplier <= 0.0) {
            return 0;
        }
        if (Double.isInfinite(rewardMultiplier)) {
            throw new IllegalArgumentException("rewardMultiplier must be finite");
        }

        int groszePerPoint = properties.getGroszePerPoint();
        if (groszePerPoint <= 0) {
            throw new IllegalStateException("groszePerPoint must be positive");
        }

        int flooredPoints = BigDecimal.valueOf(depositAmountGrosze)
                .multiply(BigDecimal.valueOf(rewardMultiplier))
                .divide(BigDecimal.valueOf(groszePerPoint), 0, RoundingMode.FLOOR)
                .intValueExact();

        return Math.max(1, flooredPoints);
    }
}
