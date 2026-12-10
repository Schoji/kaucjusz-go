package com.kaucjuszGo.domain.pet.dto;

import java.time.Instant;

import com.kaucjuszGo.domain.pet.PetMoodState;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter 
@Setter 
@NoArgsConstructor
public class PetStateResponseDto {
    private String name;
    private Integer level;
    private Integer experience;
    private Integer xpToNextLevel;

    private Integer baseHunger;
    private Integer baseMood;
    private Instant lastInteractionAt;

    private Integer currentHunger;
    private Integer currentMood;
    private PetMoodState moodState;

    private String rngSeed;
    private Long actionSeq;
    private Instant serverTime;
    private PetConfigDto config;
}
