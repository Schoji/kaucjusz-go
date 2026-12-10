package com.kaucjuszGo.domain.pet;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kaucjuszGo.domain.pet.dto.PetStateResponseDto;
import com.kaucjuszGo.domain.pet.dto.PetSyncRequestDto;
import com.kaucjuszGo.domain.pet.dto.PetSyncResponseDto;
import com.kaucjuszGo.domain.pet.dto.UpdatePetRequestDto;

import jakarta.validation.Valid;


@RestController 
@RequestMapping("/api/pet")
public class PetController {
    private final PetService petService;

    PetController(PetService petService){
        this.petService = petService;
    }

    @GetMapping
    public ResponseEntity<PetStateResponseDto> getPet(){
        return ResponseEntity.ok(petService.getCurrentUserPet());
    }

    @PostMapping("/sync")
    public ResponseEntity<PetSyncResponseDto> syncPet(@RequestBody @Valid PetSyncRequestDto request) {
        return ResponseEntity.ok(petService.syncActions(request));
    }
    
    @PatchMapping
    public ResponseEntity<PetStateResponseDto> updatePet(@RequestBody @Valid UpdatePetRequestDto request) {
        return ResponseEntity.ok(petService.updateCurrentUserPet(request));
    }
}
