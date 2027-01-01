package com.kaucjuszGo.domain.pet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

/** The same values are checked in the app: kaucjusz_frontend/test/pet_logic_test.dart. */
class PetLogicTest {

    private static final Instant START = Instant.parse("2026-12-01T12:00:00Z");
    private static final String SEED = "a3f9c0";

    private final PetProperties properties = new PetProperties();
    private final PetDecayCalculator decay = new PetDecayCalculator(properties);
    private final PetDeterministicRng rng = new PetDeterministicRng(properties);
    private final PetLevelCalculator levels = new PetLevelCalculator(properties);

    private void assertDecay(int minutes, int hunger, int mood, PetMoodState state) {
        PetCalculatedState result = decay.calculate(80, 90, START, START.plus(Duration.ofMinutes(minutes)));
        assertEquals(hunger, result.getCurrentHunger());
        assertEquals(mood, result.getCurrentMood());
        assertEquals(state, result.getMoodState());
    }

    @Test
    void hungerAndMoodFallAfterTheGracePeriod() {
        assertDecay(29, 80, 90, PetMoodState.HAPPY);
        assertDecay(30, 79, 90, PetMoodState.HAPPY);
        assertDecay(60, 77, 89, PetMoodState.HAPPY);
        assertDecay(24 * 60, 0, 20, PetMoodState.HUNGRY);
        assertDecay(7 * 24 * 60, 0, 0, PetMoodState.SLEEPING);
    }

    @Test
    void clockMovedBackDoesNotChangeThePet() {
        assertDecay(-60, 80, 90, PetMoodState.HAPPY);
    }

    @Test
    void serverAndAppDrawTheSameBonuses() {
        int[] hunger = { -4, 2, -7, 0, -7, -10 };
        int[] mood = { 4, -4, -9, -3, 0, 8 };
        int[] xp = { 2, -2, 7, -9, -4, 2 };

        for (int seq = 0; seq < 6; seq++) {
            assertEquals(hunger[seq], rng.calculatePercentDelta(SEED, seq, PetDeterministicRng.STAT_HUNGER));
            assertEquals(mood[seq], rng.calculatePercentDelta(SEED, seq, PetDeterministicRng.STAT_MOOD));
            assertEquals(xp[seq], rng.calculatePercentDelta(SEED, seq, PetDeterministicRng.STAT_XP));
        }
    }

    @Test
    void randomBonusIsRepeatableAndLimitedToTenPercent() {
        for (long seq = 0; seq < 200; seq++) {
            int delta = rng.calculatePercentDelta(SEED, seq, PetDeterministicRng.STAT_XP);
            assertEquals(delta, rng.calculatePercentDelta(SEED, seq, PetDeterministicRng.STAT_XP));
            assertTrue(Math.abs(delta) <= 10);
        }
    }

    @Test
    void experienceCanRaiseMoreThanOneLevel() {
        assertEquals(100, levels.requiredXpForNextLevel(1));
        assertEquals(150, levels.requiredXpForNextLevel(2));

        PetLevelResult result = levels.addExperience(1, 90, 170);
        assertEquals(3, result.getLevel());
        assertEquals(10, result.getExperience());
    }
}
