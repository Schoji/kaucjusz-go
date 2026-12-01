package com.kaucjuszGo.domain.pet;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kaucjuszGo.domain.pet.dto.PetConfigDto;
import com.kaucjuszGo.domain.pet.dto.PetStateResponseDto;
import com.kaucjuszGo.domain.user.UserEntity;
import com.kaucjuszGo.domain.user.UserService;

@Service 
public class PetService {
    private final PetRepository petRepository;
    private final UserService userService;
    private final PetDecayCalculator petDecayCalculator;
    private final PetLevelCalculator petLevelCalculator;
    private final PetProperties properties;
    private final Clock clock;

    PetService(PetRepository petRepository, UserService userService, PetDecayCalculator petDecayCalculator, PetLevelCalculator petLevelCalculator, PetProperties properties, Clock clock){
        this.petRepository = petRepository;
        this.userService = userService;
        this.petDecayCalculator = petDecayCalculator;
        this.petLevelCalculator = petLevelCalculator;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PetStateResponseDto getCurrentUserPet(){
        UserEntity user = userService.getCurrentUser();
        PetEntity pet = petRepository.findByUser_Id(user.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pet not found"));
        Instant serverNow = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        
        return buildPetStateResponse(pet, serverNow);
    }

    private PetStateResponseDto buildPetStateResponse(PetEntity pet, Instant serverNow){
        PetCalculatedState calculated = petDecayCalculator.calculate(pet.getBaseHunger(), pet.getBaseMood(), pet.getLastInteractionAt(), serverNow);
        int xpToNextLevel = petLevelCalculator.requiredXpForNextLevel(pet.getLevel());

        PetStateResponseDto petStateResponseDto = new PetStateResponseDto();

        petStateResponseDto.setLevel(pet.getLevel());
        petStateResponseDto.setExperience(pet.getExperience());
        petStateResponseDto.setBaseHunger(pet.getBaseHunger());
        petStateResponseDto.setBaseMood(pet.getBaseMood());
        petStateResponseDto.setRngSeed(pet.getRngSeed());
        petStateResponseDto.setActionSeq(pet.getActionSeq());
        petStateResponseDto.setLastInteractionAt(pet.getLastInteractionAt().truncatedTo(ChronoUnit.SECONDS));

        petStateResponseDto.setCurrentHunger(calculated.getCurrentHunger());
        petStateResponseDto.setCurrentMood(calculated.getCurrentMood());
        petStateResponseDto.setMoodState(calculated.getMoodState());

        petStateResponseDto.setXpToNextLevel(xpToNextLevel);
        petStateResponseDto.setServerTime(serverNow);
        
        petStateResponseDto.setConfig(PetConfigDto.from(properties));

        return petStateResponseDto;
    }
}
