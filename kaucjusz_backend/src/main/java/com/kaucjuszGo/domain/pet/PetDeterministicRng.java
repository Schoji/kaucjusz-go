package com.kaucjuszGo.domain.pet;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.springframework.stereotype.Component;

@Component 
public class PetDeterministicRng {
    private final PetProperties properties;
    public static final String STAT_HUNGER = "HUNGER";
    public static final String STAT_MOOD = "MOOD";
    public static final String STAT_XP = "XP";

    PetDeterministicRng(PetProperties properties){
        this.properties = properties;
    }

    public int calculatePercentDelta(String rngSeed, long actionSeq, String statName){
        if (rngSeed == null || rngSeed.isBlank() || statName == null || statName.isBlank() || actionSeq < 0){
            throw new IllegalArgumentException();
        }

        int variance = properties.getRngVariancePercent();

        if (variance == 0){
            return 0;
        }

        String input = rngSeed + ":" + actionSeq + ":" + statName;

        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            long unsigned = ByteBuffer.wrap(hash).getInt() & 0xFFFFFFFFL;
            long range = 2L * variance + 1L;
            return (int) (unsigned % range) - variance;
            
        } catch (NoSuchAlgorithmException e){
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public int applyVariance(int baseGain, String rngSeed, long actionSeq, String statName) {
        return applyVariance(baseGain, rngSeed, actionSeq, statName, 0);
    }

        public int applyVariance(int baseGain, String rngSeed, long actionSeq, String statName, int bonusPercent) {
        if (baseGain < 0){
            throw new IllegalArgumentException();
        }

        if (baseGain == 0) {
            return 0;
        }

        int percentDelta = calculatePercentDelta(rngSeed, actionSeq, statName);

        return Math.max(0, (baseGain * (100 + percentDelta + bonusPercent) + 50) / 100);
    }
}
