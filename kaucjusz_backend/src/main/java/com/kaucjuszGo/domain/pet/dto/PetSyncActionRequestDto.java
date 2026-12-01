package com.kaucjuszGo.domain.pet.dto;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
 
@Getter 
@Setter 
public class PetSyncActionRequestDto {
    @NotNull 
    private UUID operationId;
    @NotNull 
    private PetActionType actionType;
    @NotNull 
    @Min(0)
    private Long expectedSeq;
    @NotNull 
    private Instant clientTimestamp;
}
