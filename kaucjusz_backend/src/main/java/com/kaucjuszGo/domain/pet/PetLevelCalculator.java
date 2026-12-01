package com.kaucjuszGo.domain.pet;

import org.springframework.stereotype.Component;

@Component
public class PetLevelCalculator {
    private final PetProperties properties;

    PetLevelCalculator(PetProperties properties){
        this.properties = properties;
    }

    public int requiredXpForNextLevel(int currentLevel){
        if (currentLevel < 1){
            throw new IllegalArgumentException();
        }

        return Math.addExact(
            properties.getBaseXpToLevelUp(), 
            Math.multiplyExact(currentLevel - 1, properties.getXpStepPerLevel())
        );
    }

    public PetLevelResult addExperience(int currentLevel, int currentExperience, int xpGain){
        if (currentLevel < 1 || currentExperience < 0 || xpGain < 0){
            throw new IllegalArgumentException();
        }

        int level = currentLevel;
        int xp = Math.addExact(currentExperience, xpGain);
        int levelsGained = 0;

        while (xp >= requiredXpForNextLevel(level)){
            xp -= requiredXpForNextLevel(level);
            level++;
            levelsGained++;
        }

        return new PetLevelResult(level, xp, levelsGained);
    }
}
