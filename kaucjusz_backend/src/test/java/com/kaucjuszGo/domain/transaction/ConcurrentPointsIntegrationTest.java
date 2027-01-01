package com.kaucjuszGo.domain.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kaucjuszGo.IntegrationTest;
import com.kaucjuszGo.domain.receipt.ReceiptEntity;
import com.kaucjuszGo.domain.receipt.ReceiptRepository;
import com.kaucjuszGo.domain.receipt.ReceiptScanStatus;
import com.kaucjuszGo.domain.receipt.ScanType;
import com.kaucjuszGo.domain.user.UserRepository;

/** Points awarded by the receipt worker must survive a request that runs at the same time. */
class ConcurrentPointsIntegrationTest extends IntegrationTest {

    @Autowired
    private PointService pointService;
    @Autowired
    private ReceiptRepository receipts;
    @Autowired
    private UserRepository users;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void feedingDuringReceiptSettlementKeepsAwardedPoints() throws Exception {
        String token = registerUser("Karmiciel", "zachodniopomorskie");
        setPoints(token, 100);
        setPet(token, 50, 50);

        whileAwarding(token, 150, () -> mockMvc.perform(as(token, json(post("/api/pet/sync"), feed(0))))
                .andExpect(status().isOk()));

        assertThat(points(token)).isEqualTo(230);
        assertThat(ledger(token)).isEqualTo(130);
    }

    @Test
    void nicknameChangeDuringReceiptSettlementKeepsAwardedPoints() throws Exception {
        String token = registerUser("Stary", "zachodniopomorskie");
        setPoints(token, 100);

        whileAwarding(token, 150, () -> mockMvc.perform(as(token, json(patch("/api/users/me"),
                "{\"nickname\":\"Nowy\"}"))).andExpect(status().isOk()));

        assertThat(points(token)).isEqualTo(250);
    }

    /** Runs the request while the award holds the row lock, then commits the award. */
    private void whileAwarding(String token, int amount, Callable<?> request) throws Exception {
        UUID userId = users.findUserByFirebaseUid(token).orElseThrow().getId();
        ReceiptEntity scan = newScan(userId);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch awarded = new CountDownLatch(1);
            CountDownLatch commit = new CountDownLatch(1);
            Future<?> award = pool.submit(() -> new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
                pointService.awardPoints(userId, amount, TransactionType.SCAN, scan);
                awarded.countDown();
                await(commit);
            }));
            assertThat(awarded.await(10, TimeUnit.SECONDS)).isTrue();
            Future<?> running = pool.submit(request);
            waitForBlockedQuery();
            commit.countDown();
            award.get(10, TimeUnit.SECONDS);
            running.get(10, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
    }

    private void waitForBlockedQuery() throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            Integer blocked = jdbc.queryForObject(
                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock'", Integer.class);
            if (blocked != null && blocked > 0) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("The request never waited for the row lock");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private ReceiptEntity newScan(UUID userId) {
        ReceiptEntity scan = new ReceiptEntity();
        scan.setUser(users.getReferenceById(userId));
        scan.setScanType(ScanType.OCR_SCAN);
        scan.setStatus(ReceiptScanStatus.PRZETWARZANY);
        return receipts.saveAndFlush(scan);
    }

    private static String feed(long seq) {
        return "{\"actions\":[{\"operationId\":\"%s\",\"actionType\":\"FEED\",\"expectedSeq\":%d,\"clientTimestamp\":\"%s\"}]}"
                .formatted(UUID.randomUUID(), seq, Instant.now());
    }

    private int points(String token) {
        return jdbc.queryForObject("SELECT current_points FROM users WHERE firebase_uid = ?", Integer.class, token);
    }

    private int ledger(String token) {
        return jdbc.queryForObject("SELECT coalesce(sum(amount), 0) FROM point_transactions t "
                + "JOIN users u ON u.id = t.user_id WHERE u.firebase_uid = ?", Integer.class, token);
    }
}
