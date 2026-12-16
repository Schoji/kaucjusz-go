package com.kaucjuszGo.domain.receipt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.kaucjuszGo.domain.receipt.ReceiptAiAnalyzer.ReceiptAnalysisResult;
import com.kaucjuszGo.domain.receipt.ReceiptDeduplicationService.FinalizeReceiptScanCommand;
import com.kaucjuszGo.domain.receipt.hash.ReceiptHasher;
import com.kaucjuszGo.domain.receipt.parser.ParsedReceipt;
import com.kaucjuszGo.domain.receipt.reader.RawReceiptExtraction;
import com.kaucjuszGo.domain.receipt.scoring.ReceiptConfidenceScorer.ConfidenceScoreResult;
import com.kaucjuszGo.domain.transaction.PointService;
import com.kaucjuszGo.domain.transaction.TransactionType;
import com.kaucjuszGo.domain.user.UserEntity;

class ReceiptSettlementServiceTest {

    private final ReceiptScannerProperties properties = new ReceiptScannerProperties();
    private final ReceiptHasher hasher = new ReceiptHasher();
    private ReceiptDeduplicationService deduplicationService;
    private PointService pointService;
    private ReceiptSettlementService settlementService;
    private UUID userId;

    @BeforeEach
    void setUp() {
        deduplicationService = mock(ReceiptDeduplicationService.class);
        pointService = mock(PointService.class);
        settlementService = new ReceiptSettlementService(
                new ReceiptPointsCalculator(properties),
                deduplicationService,
                pointService,
                properties
        );
        userId = UUID.randomUUID();

        when(deduplicationService.finalizeScan(any(), any())).thenAnswer(invocation -> {
            FinalizeReceiptScanCommand cmd = invocation.getArgument(0);
            @SuppressWarnings("unchecked")
            Consumer<ReceiptEntity> callback = invocation.getArgument(1);

            UserEntity user = new UserEntity();
            user.setId(userId);

            ReceiptEntity entity = new ReceiptEntity();
            entity.setId(cmd.scanId());
            entity.setUser(user);
            entity.setStatus(cmd.targetStatus());
            entity.setPointsAwarded(cmd.pointsAwarded());
            entity.setDepositAmount(cmd.depositAmount());
            entity.setBottlesCount(cmd.bottlesCount());
            entity.setRejectionReason(cmd.rejectionReason());

            callback.accept(entity);
            return entity;
        });
    }

    @Test
    void shouldAcceptLidlNonDepositOnlyReceiptUsingTotalAmount() {
        UUID scanId = UUID.randomUUID();
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000102000001712165021", 0, 10, 10
        );
        FinalizeReceiptScanCommand cmd = settleAndCapture(scanId, parsed, 100);

        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, cmd.targetStatus());
        assertNull(cmd.rejectionReason());
        assertEquals(new BigDecimal("0.10"), cmd.depositAmount());
        assertEquals(1, cmd.bottlesCount());
        assertEquals(2, cmd.pointsAwarded());
        verify(pointService).awardPoints(eq(userId), eq(2), eq(TransactionType.SCAN), any(ReceiptEntity.class));
    }

    @Test
    void shouldSettleMixedLidlReceiptUsingCombinedTotalAndBothBottleUnits() {
        UUID scanId = UUID.randomUUID();
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201005802016501240264859", 1650, 580, 2230
        );
        FinalizeReceiptScanCommand cmd = settleAndCapture(scanId, parsed, 100);

        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, cmd.targetStatus());
        assertEquals(new BigDecimal("22.30"), cmd.depositAmount());
        assertEquals(91, cmd.bottlesCount());
        assertEquals(446, cmd.pointsAwarded());
        verify(pointService).awardPoints(eq(userId), eq(446), eq(TransactionType.SCAN), any(ReceiptEntity.class));
    }

    @Test
    void shouldStoreFullAmountAndBottleCountForVerificationReceiptWithoutAwardingPoints() {
        UUID scanId = UUID.randomUUID();
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.DO_WERYFIKACJI,
                "201000702189501691150423", 18950, 70, 19020
        );
        FinalizeReceiptScanCommand cmd = settleAndCapture(scanId, parsed, 65);

        assertEquals(ReceiptScanStatus.DO_WERYFIKACJI, cmd.targetStatus());
        assertEquals(new BigDecimal("190.20"), cmd.depositAmount());
        assertEquals(386, cmd.bottlesCount());
        assertEquals(0, cmd.pointsAwarded());
        verify(pointService, never()).awardPoints(any(), any(Integer.class), any(), any());
    }

    @Test
    void shouldRejectReceiptWhenBothDepositAndNonDepositAreZero() {
        UUID scanId = UUID.randomUUID();
        var parsed = new ParsedReceipt(
                RetailOperator.LIDL, ReceiptScanStatus.ZAAKCEPTOWANY,
                "201000002000001712165021", 0, 0, 0
        );
        FinalizeReceiptScanCommand cmd = settleAndCapture(scanId, parsed, 80);

        assertEquals(ReceiptScanStatus.ODRZUCONY, cmd.targetStatus());
        assertEquals(ReceiptRejectionReason.ZERO_DEPOSIT, cmd.rejectionReason());
        assertEquals(0, cmd.pointsAwarded());
        verify(pointService, never()).awardPoints(any(), any(Integer.class), any(), any());
    }

    @Test
    void shouldUseVerifiedTotalItemsCountInsteadOfDividingByDepositUnit() {
        UUID scanId = UUID.randomUUID();
        var parsed = new ParsedReceipt(
                RetailOperator.KAUFLAND, ReceiptScanStatus.ZAAKCEPTOWANY,
                "9670484904184040068001027286", 2400, 0, 2400
        ).withItems(List.of(), 3);

        FinalizeReceiptScanCommand cmd = settleAndCapture(scanId, parsed, 90);

        assertEquals(ReceiptScanStatus.ZAAKCEPTOWANY, cmd.targetStatus());
        assertEquals(new BigDecimal("24.00"), cmd.depositAmount());
        assertEquals(3, cmd.bottlesCount());
        assertEquals(480, cmd.pointsAwarded());
    }

    private FinalizeReceiptScanCommand settleAndCapture(UUID scanId, ParsedReceipt parsed, int score) {
        var extraction = new RawReceiptExtraction(parsed.rawBarcode(), "CODE_128");
        var scoreResult = new ConfidenceScoreResult(score, parsed.status(), false, 1.0, List.of());
        var analysis = new ReceiptAnalysisResult(extraction, parsed, hasher.computeHashes(parsed), List.of(), scoreResult);

        settlementService.settle(scanId, analysis);

        ArgumentCaptor<FinalizeReceiptScanCommand> captor = ArgumentCaptor.forClass(FinalizeReceiptScanCommand.class);
        verify(deduplicationService).finalizeScan(captor.capture(), any());
        return captor.getValue();
    }
}
