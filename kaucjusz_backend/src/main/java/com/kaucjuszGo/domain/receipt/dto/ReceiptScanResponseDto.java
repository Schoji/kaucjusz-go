package com.kaucjuszGo.domain.receipt.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.kaucjuszGo.domain.receipt.ReceiptEntity;
import com.kaucjuszGo.domain.receipt.ReceiptRejectionReason;
import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReceiptScanResponseDto {
    private UUID id;
    private ReceiptScanStatus status;
    private ReceiptRejectionReason rejectionReason;
    private String storeName;
    private BigDecimal depositAmount;
    private Integer bottlesCount;
    private Integer pointsAwarded;
    private Boolean fallbackMode;
    private Instant scannedAt;

    public static ReceiptScanResponseDto from(ReceiptEntity entity) {
        ReceiptScanResponseDto dto = new ReceiptScanResponseDto();
        dto.setId(entity.getId());
        dto.setStatus(entity.getStatus());
        dto.setRejectionReason(entity.getRejectionReason());
        dto.setStoreName(entity.getStoreName());
        dto.setDepositAmount(entity.getDepositAmount());
        dto.setBottlesCount(entity.getBottlesCount());
        dto.setPointsAwarded(entity.getPointsAwarded());
        dto.setFallbackMode(entity.getFallbackMode());
        dto.setScannedAt(entity.getScannedAt());
        return dto;
    }
}
