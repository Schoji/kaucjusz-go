package com.kaucjuszGo.domain.pet;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter 
@AllArgsConstructor 
public class PetCalculatedState {
    private final int currentHunger;
    private final int currentMood;
    private final PetMoodState moodState;
}
