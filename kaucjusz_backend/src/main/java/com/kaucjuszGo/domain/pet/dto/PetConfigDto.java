package com.kaucjuszGo.domain.pet.dto;

import com.kaucjuszGo.domain.pet.PetProperties;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter 
@Setter
@NoArgsConstructor  
public class PetConfigDto {
    private int gracePeriodMinutes;
    private int tickMinutes;
    private int hungerDecayPerTick;
    private int moodDecayEveryNTicks;
    private int hungryMoodThreshold;
    private int maxDecayTicks;
    private int feedCostPoints;
    private int feedBaseHungerGain;
    private int feedBaseMoodGain;
    private int feedBaseXpGain;
    private int rngVariancePercent;
    private int baseXpToLevelUp;
    private int xpStepPerLevel;
    private int maxOfflineHours;
    private int maxFutureDriftSeconds;
    private int maxSyncBatchSize;
    private int playHungerCost;
    private int playMinHunger;
    private int playBaseMoodGain;
    private int playBaseXpGain;
    private int feedHappyMoodThreshold;
    private int feedHappyBonusPercent;

    public static PetConfigDto from(PetProperties properties){
        PetConfigDto petConfigDto = new PetConfigDto();

        petConfigDto.setGracePeriodMinutes(properties.getGracePeriodMinutes());
        petConfigDto.setTickMinutes(properties.getTickMinutes());
        petConfigDto.setHungerDecayPerTick(properties.getHungerDecayPerTick());
        petConfigDto.setMoodDecayEveryNTicks(properties.getMoodDecayEveryNTicks());
        petConfigDto.setHungryMoodThreshold(properties.getHungryMoodThreshold());
        petConfigDto.setMaxDecayTicks(properties.getMaxDecayTicks());
        petConfigDto.setFeedCostPoints(properties.getFeedCostPoints());
        petConfigDto.setFeedBaseHungerGain(properties.getFeedBaseHungerGain());
        petConfigDto.setFeedBaseMoodGain(properties.getFeedBaseMoodGain());
        petConfigDto.setFeedBaseXpGain(properties.getFeedBaseXpGain());
        petConfigDto.setRngVariancePercent(properties.getRngVariancePercent());
        petConfigDto.setBaseXpToLevelUp(properties.getBaseXpToLevelUp());
        petConfigDto.setXpStepPerLevel(properties.getXpStepPerLevel());
        petConfigDto.setMaxOfflineHours(properties.getMaxOfflineHours());
        petConfigDto.setMaxFutureDriftSeconds(properties.getMaxFutureDriftSeconds());
        petConfigDto.setMaxSyncBatchSize(properties.getMaxSyncBatchSize());
        petConfigDto.setPlayHungerCost(properties.getPlayHungerCost());
        petConfigDto.setPlayMinHunger(properties.getPlayMinHunger());
        petConfigDto.setPlayBaseMoodGain(properties.getPlayBaseMoodGain());
        petConfigDto.setPlayBaseXpGain(properties.getPlayBaseXpGain());
        petConfigDto.setFeedHappyMoodThreshold(properties.getFeedHappyMoodThreshold());
        petConfigDto.setFeedHappyBonusPercent(properties.getFeedHappyBonusPercent());

        return petConfigDto;
    }
}
