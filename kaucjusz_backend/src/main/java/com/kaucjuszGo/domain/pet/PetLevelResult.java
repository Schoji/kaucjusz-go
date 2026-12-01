package com.kaucjuszGo.domain.pet;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter 
@AllArgsConstructor 
public class PetLevelResult {
    private final int level;
    private final int experience;
    private final int levelsGained;
}
