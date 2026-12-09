package com.kaucjuszGo.domain.receipt;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Min;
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
}
