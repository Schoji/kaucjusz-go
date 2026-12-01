package com.kaucjuszGo.domain.pet.dto;

import java.util.UUID;

import lombok.Getter;
import lombok.Setter;

@Getter 
@Setter 
public class RejectedPetOperationDto {
    private UUID operationId;
    private PetSyncRejectionReason reason;
}
