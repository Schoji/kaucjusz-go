package com.kaucjuszGo.domain.pet;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kaucjuszGo.domain.pet.dto.PetStateResponseDto;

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
}
