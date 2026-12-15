package com.kaucjuszGo.domain.receipt;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "kaucjusz.receipt")
public class ReceiptScannerProperties {

    @Min(1)
    private int maxAutoApproveGrosze = 15000;

    @Min(1)
    private int depositUnitGrosze = 50;

    @Min(1)
    private int nonDepositUnitGrosze = 10;

    @Min(0)
    private int maxOcrAmountDiffGrosze = 0;

    private boolean shadowMode = false;

    private boolean ocrEnabled = true;

    private boolean fullReceiptOcrEnabled = true;

    private String tesseractCommand = "tesseract";

    @Min(1)
    private int maxReceiptAgeDays = 100;

    @Min(0)
    private int maxFutureDays = 1;

    @Min(0)
    @Max(100)
    private int autoApproveMinScore = 75;

    @Min(0)
    @Max(100)
    private int rejectBelowScore = 30;

    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double fallbackRewardMultiplier = 0.5;

    @Min(1)
    private int groszePerPoint = 5;

    @Min(1)
    private int maxUploadSizeBytes = 10 * 1024 * 1024; // 10 MB

    @NotBlank
    private String storageDir = "./data/receipts";

    @Min(1)
    private int imageRetentionDays = 100;

    @NotBlank
    private String cleanupCron = "0 0 3 * * *"; // Every day at 3 AM

    @Min(1)
    private int workerPoolSize = 2;

    @Min(1)
    private int workerQueueCapacity = 100;
}
