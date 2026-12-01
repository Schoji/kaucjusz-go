package com.kaucjuszGo.domain.pet;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedPetOperationRepository extends JpaRepository<ProcessedPetOperationEntity, UUID> {

}
