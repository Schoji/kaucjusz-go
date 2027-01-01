package com.kaucjuszGo.domain.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.kaucjuszGo.core.exception.InsufficientPointsException;
import com.kaucjuszGo.core.exception.InvalidPointOperationException;

class UserEntityTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    private final UserEntity user = new UserEntity();

    @Test
    void spendingLowersOnlyTheCurrentBalance() {
        user.creditPoints(100);
        user.debitPoints(30);

        assertEquals(70, user.getCurrentPoints());
        assertEquals(100, user.getLifetimePoints());
    }

    @Test
    void balanceCannotGoBelowZero() {
        user.creditPoints(10);

        assertThrows(InsufficientPointsException.class, () -> user.debitPoints(11));
        assertThrows(InvalidPointOperationException.class, () -> user.debitPoints(0));
        assertThrows(InvalidPointOperationException.class, () -> user.creditPoints(-5));
        assertEquals(10, user.getCurrentPoints());
    }

    @Test
    void streakGrowsDailyAndResetsAfterABreak() {
        user.recordScanStreak(DAY);
        user.recordScanStreak(DAY);
        assertEquals(1, user.getCurrentStreak());

        user.recordScanStreak(DAY.plusDays(1));
        assertEquals(2, user.getCurrentStreak());

        user.recordScanStreak(DAY.plusDays(3));
        assertEquals(1, user.getCurrentStreak());
    }
}
