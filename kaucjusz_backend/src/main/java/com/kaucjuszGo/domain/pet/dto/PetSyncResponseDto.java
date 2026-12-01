package com.kaucjuszGo.domain.pet.dto;

import java.util.List;
import java.util.UUID;

import com.kaucjuszGo.domain.transaction.dto.PointsBalanceDto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter 
@Setter 
@NoArgsConstructor
@AllArgsConstructor
public class PetSyncResponseDto {
    private List<UUID> appliedOperationIds;
    private List <RejectedPetOperationDto> rejectedOperations;
    private PetStateResponseDto pet;
    private PointsBalanceDto balance;
}
