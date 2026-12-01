package com.kaucjuszGo.domain.pet.dto;

public enum PetSyncRejectionReason {
    SEQUENCE_MISMATCH, 
    INVALID_TIMESTAMP, 
    PET_ALREADY_FULL, 
    INSUFFICIENT_POINTS
}
