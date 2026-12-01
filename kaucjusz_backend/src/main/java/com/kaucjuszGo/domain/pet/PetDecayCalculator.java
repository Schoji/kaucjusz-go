package com.kaucjuszGo.domain.pet;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Component;

@Component 
public class PetDecayCalculator {
    private final PetProperties properties;

    PetDecayCalculator(PetProperties properties){
        this.properties = properties;
    }

    public PetCalculatedState calculate(int baseHunger, int baseMood, Instant lastInteractionAt, Instant targetTime){
        if (lastInteractionAt  == null || targetTime == null) {
            throw new IllegalArgumentException();
        }

        baseHunger = Math.clamp(baseHunger, 0, 100);

        Instant from = lastInteractionAt.truncatedTo(ChronoUnit.SECONDS);
        Instant to = targetTime.truncatedTo(ChronoUnit.SECONDS);
        long elapsedMinutes = Math.max(0L, ChronoUnit.MINUTES.between(from, to));

        long ticks;

        if (elapsedMinutes < properties.getGracePeriodMinutes()){
            ticks = 0;
        } else {
            ticks = 1 + (elapsedMinutes - properties.getGracePeriodMinutes()) / properties.getTickMinutes();
        }

        int cappedTicks = (int) Math.min(ticks, properties.getMaxDecayTicks());

        int hunger = Math.clamp(baseHunger, 0, 100);
        int mood = Math.clamp(baseMood, 0, 100);

        for (int t = 1; t <= cappedTicks; t++){
            hunger = Math.max(0, hunger - properties.getHungerDecayPerTick());

            if (hunger < properties.getHungryMoodThreshold() || t % properties.getMoodDecayEveryNTicks() == 0){
                mood = Math.max(0, mood - 1);
            }

            if (hunger == 0 && mood == 0){
                break;
            }
        }
        return new PetCalculatedState(hunger, mood, resolveMoodState(hunger, mood));
    }

    private PetMoodState resolveMoodState(int hunger, int mood){
        if (hunger == 0 && mood == 0){
            return PetMoodState.SLEEPING;
        }
        if (hunger < properties.getHungryMoodThreshold()){
            return PetMoodState.HUNGRY;
        }
        if (mood >= 70){
            return PetMoodState.HAPPY;
        }
        return PetMoodState.NEUTRAL;
    }

}
