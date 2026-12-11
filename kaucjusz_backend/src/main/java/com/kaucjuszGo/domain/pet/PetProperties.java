package com.kaucjuszGo.domain.pet;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter 
@Setter 
@Validated 
@ConfigurationProperties(prefix = "kaucjusz.pet")
public class PetProperties {
    // Decay
    @Min(0)
    private int gracePeriodMinutes = 30;

    @Min(1)
    private int tickMinutes = 15;

    @Min(1)
    private int hungerDecayPerTick = 1;

    @Min(1)
    private int moodDecayEveryNTicks = 2;

    @Min(0)
    @Max(100)
    private int hungryMoodThreshold = 30;

    @Min(1)
    private int maxDecayTicks = 500;

    // RNG and feed
    @Min(1)
    private int feedCostPoints = 20;

    @Min(1)
    private int feedBaseHungerGain = 25;

    @Min(0)
    private int feedBaseMoodGain = 10;

    @Min(1)
    private int feedBaseXpGain = 20;

    @Min(0)
    @Max(50)
    private int rngVariancePercent = 10;

    // Leveling
    @Min(1)
    private int baseXpToLevelUp = 100;

    @Min(0)
    private int xpStepPerLevel = 50;

    // Sync Limits
    @Min(1)
    private int maxOfflineHours = 48;

    @Min(0)
    private int maxFutureDriftSeconds = 120;

    @Min(1)
    private int maxSyncBatchSize = 50;

    @Min(1)
    private int playHungerCost = 10;

    @Min(0)
    private int playMinHunger = 15;

    @Min(1)
    private int playBaseMoodGain = 25;

    @Min(1)
    private int playBaseXpGain = 5;

    @Min(0)
    @Max(100)
    private int feedHappyMoodThreshold = 70;

    @Min(0)
    @Max(100)
    private int feedHappyBonusPercent = 10;
}
