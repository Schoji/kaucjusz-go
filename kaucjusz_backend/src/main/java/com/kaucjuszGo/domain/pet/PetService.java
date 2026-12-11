package com.kaucjuszGo.domain.pet;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kaucjuszGo.domain.pet.dto.PetConfigDto;
import com.kaucjuszGo.domain.pet.dto.PetStateResponseDto;
import com.kaucjuszGo.domain.pet.dto.PetSyncActionRequestDto;
import com.kaucjuszGo.domain.pet.dto.PetSyncRejectionReason;
import com.kaucjuszGo.domain.pet.dto.PetSyncRequestDto;
import com.kaucjuszGo.domain.pet.dto.PetSyncResponseDto;
import com.kaucjuszGo.domain.pet.dto.RejectedPetOperationDto;
import com.kaucjuszGo.domain.pet.dto.UpdatePetRequestDto;
import com.kaucjuszGo.domain.transaction.PointService;
import com.kaucjuszGo.domain.transaction.TransactionType;
import com.kaucjuszGo.domain.transaction.dto.PointsBalanceDto;
import com.kaucjuszGo.domain.user.UserEntity;
import com.kaucjuszGo.domain.user.UserService;

@Service 
public class PetService {
    private final PetRepository petRepository;
    private final UserService userService;
    private final PetDecayCalculator petDecayCalculator;
    private final PetLevelCalculator petLevelCalculator;
    private final ProcessedPetOperationRepository processedPetOperationRepository;
    private final PointService pointService; 
    private final PetDeterministicRng petDeterministicRng;
    private final PetProperties properties;
    private final Clock clock;

    PetService(PetRepository petRepository, PetDeterministicRng petDeterministicRng, UserService userService, PointService pointService, ProcessedPetOperationRepository processedPetOperationRepository, PetDecayCalculator petDecayCalculator, PetLevelCalculator petLevelCalculator, PetProperties properties, Clock clock){
        this.petRepository = petRepository;
        this.userService = userService;
        this.petDecayCalculator = petDecayCalculator;
        this.processedPetOperationRepository = processedPetOperationRepository;
        this.pointService = pointService;
        this.petDeterministicRng = petDeterministicRng;
        this.petLevelCalculator = petLevelCalculator;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional public PetSyncResponseDto syncActions(PetSyncRequestDto request){

        UUID currentUserId = userService.getCurrentUser().getId();
        UserEntity user = userService.getActiveUserForUpdate(currentUserId);
        PetEntity pet = petRepository.findByUserIdForUpdate(currentUserId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pet not found"));

        Instant serverNow = clock.instant().truncatedTo(ChronoUnit.SECONDS);

        List<UUID> appliedOperationIds = new ArrayList<>();
        List<RejectedPetOperationDto> rejectedOperations = new ArrayList<>();
        Set<UUID> seenInBatch = new HashSet<>();

        List<PetSyncActionRequestDto> actions = request.getActions();

        for (int i = 0; i < actions.size(); i++){
            PetSyncActionRequestDto action = actions.get(i);

            UUID opId = action.getOperationId();

            if (seenInBatch.contains(opId) || processedPetOperationRepository.existsById(opId)){
                appliedOperationIds.add(opId);
                continue;
            }

            if (!action.getExpectedSeq().equals(pet.getActionSeq())){
                rejectFrom(actions, i, PetSyncRejectionReason.SEQUENCE_MISMATCH, rejectedOperations); 
                break;
            }

            Instant clientTs = action.getClientTimestamp().truncatedTo(ChronoUnit.SECONDS);
            Instant lastInteraction = pet.getLastInteractionAt().truncatedTo(ChronoUnit.SECONDS);
            boolean invalidTime = clientTs.isBefore(lastInteraction)
                    || clientTs.isBefore(serverNow.minus(properties.getMaxOfflineHours(), ChronoUnit.HOURS))
                    || clientTs.isAfter(serverNow.plusSeconds(properties.getMaxFutureDriftSeconds()));

            if (invalidTime) {
                rejectFrom(actions, i, PetSyncRejectionReason.INVALID_TIMESTAMP, rejectedOperations); 
                break;
            }
               
            PetCalculatedState calculated = petDecayCalculator.calculate(pet.getBaseHunger(), pet.getBaseMood(), lastInteraction, clientTs);

            PetSyncRejectionReason rejection = switch (action.getActionType()) {
                case FEED -> applyFeed(user, pet, action, calculated, clientTs);
                case PLAY -> applyPlay(pet, action, calculated, clientTs);
            };
            if (rejection != null) {
                rejectFrom(actions, i, rejection, rejectedOperations);
                break;
            }

            ProcessedPetOperationEntity processedPetOperationEntity = new ProcessedPetOperationEntity();
            processedPetOperationEntity.setOperationId(opId);
            processedPetOperationEntity.setUser(user);
            processedPetOperationEntity.setProcessedAt(serverNow);
            processedPetOperationRepository.saveAndFlush(processedPetOperationEntity);

            seenInBatch.add(opId);
            appliedOperationIds.add(opId);
        }



        return new PetSyncResponseDto(appliedOperationIds, rejectedOperations, buildPetStateResponse(pet, serverNow), PointsBalanceDto.from(user));
    }

    @Transactional(readOnly = true)
    public PetStateResponseDto getCurrentUserPet(){
        UserEntity user = userService.getCurrentUser();
        PetEntity pet = petRepository.findByUser_Id(user.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pet not found"));
        Instant serverNow = clock.instant().truncatedTo(ChronoUnit.SECONDS);
        
        return buildPetStateResponse(pet, serverNow);
    }

    @Transactional 
    public PetStateResponseDto updateCurrentUserPet(UpdatePetRequestDto request){
        UserEntity user = userService.getActiveUserForUpdate(userService.getCurrentUser().getId());
        PetEntity pet = petRepository.findByUserIdForUpdate(user.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pet not found"));
        Instant serverNow = clock.instant().truncatedTo(ChronoUnit.SECONDS);

        if (request.getName() != null && !request.getName().isBlank()){
            pet.setName(request.getName());
            petRepository.saveAndFlush(pet);
        }

        return buildPetStateResponse(pet, serverNow);
    }

    private PetStateResponseDto buildPetStateResponse(PetEntity pet, Instant serverNow){
        PetCalculatedState calculated = petDecayCalculator.calculate(pet.getBaseHunger(), pet.getBaseMood(), pet.getLastInteractionAt(), serverNow);
        int xpToNextLevel = petLevelCalculator.requiredXpForNextLevel(pet.getLevel());

        PetStateResponseDto petStateResponseDto = new PetStateResponseDto();

        petStateResponseDto.setName(pet.getName());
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

    private void rejectFrom(List<PetSyncActionRequestDto> actions, int failedIndex,
        PetSyncRejectionReason reason, List<RejectedPetOperationDto> rejected) {
    for (int j = failedIndex; j < actions.size(); j++) {
        RejectedPetOperationDto dto = new RejectedPetOperationDto();
        dto.setOperationId(actions.get(j).getOperationId());
        dto.setReason(j == failedIndex ? reason : PetSyncRejectionReason.SEQUENCE_MISMATCH);
        rejected.add(dto);
        }
    }

    
    private PetSyncRejectionReason applyFeed(UserEntity user, PetEntity pet, PetSyncActionRequestDto action, PetCalculatedState calculated, Instant clientTs){
        if (calculated.getCurrentHunger() >= 100){
            return PetSyncRejectionReason.PET_ALREADY_FULL;
        }

        if (user.getCurrentPoints() < properties.getFeedCostPoints()){
            return PetSyncRejectionReason.INSUFFICIENT_POINTS;
        }

        pointService.spendPoints(user.getId(), properties.getFeedCostPoints(), TransactionType.FEED_PET);

        int happyBonus = calculated.getCurrentMood() >= properties.getFeedHappyMoodThreshold() ? properties.getFeedHappyBonusPercent() : 0;
    
        int rngXp = petDeterministicRng.applyVariance(properties.getFeedBaseXpGain(), pet.getRngSeed(), action.getExpectedSeq(), PetDeterministicRng.STAT_XP, happyBonus);
        int rngMood = petDeterministicRng.applyVariance(properties.getFeedBaseMoodGain(), pet.getRngSeed(), action.getExpectedSeq(), PetDeterministicRng.STAT_MOOD);
        int rngHunger = petDeterministicRng.applyVariance(properties.getFeedBaseHungerGain(), pet.getRngSeed(), action.getExpectedSeq(), PetDeterministicRng.STAT_HUNGER);
        
        PetLevelResult levelResult = petLevelCalculator.addExperience(pet.getLevel(), pet.getExperience(), rngXp);


        pet.setLevel(levelResult.getLevel());
        pet.setExperience(levelResult.getExperience());
        pet.setBaseHunger(Math.min(100, calculated.getCurrentHunger() + rngHunger));
        pet.setBaseMood(Math.min(100, calculated.getCurrentMood() + rngMood));
        pet.setLastInteractionAt(clientTs);
        pet.setActionSeq(pet.getActionSeq() + 1);

        petRepository.saveAndFlush(pet);

        return null;
    }

    private PetSyncRejectionReason applyPlay(PetEntity pet, PetSyncActionRequestDto action, PetCalculatedState calculated, Instant clientTs){
        if (calculated.getCurrentMood() >= 100) return PetSyncRejectionReason.PET_ALREADY_HAPPY;
        if (calculated.getCurrentHunger() < properties.getPlayMinHunger()) return PetSyncRejectionReason.PET_TOO_HUNGRY;

        int rngXp = petDeterministicRng.applyVariance(properties.getPlayBaseXpGain(), pet.getRngSeed(), action.getExpectedSeq(), PetDeterministicRng.STAT_XP);
        int rngMood = petDeterministicRng.applyVariance(properties.getPlayBaseMoodGain(), pet.getRngSeed(), action.getExpectedSeq(), PetDeterministicRng.STAT_MOOD);

        PetLevelResult levelResult = petLevelCalculator.addExperience(pet.getLevel(), pet.getExperience(), rngXp);

        pet.setLevel(levelResult.getLevel());
        pet.setExperience(levelResult.getExperience());
        pet.setBaseHunger(Math.max(0, calculated.getCurrentHunger() - properties.getPlayHungerCost()));
        pet.setBaseMood(Math.min(100, calculated.getCurrentMood() + rngMood));
        pet.setLastInteractionAt(clientTs);
        pet.setActionSeq(pet.getActionSeq() + 1);

        petRepository.saveAndFlush(pet);
        return null;
    }
}
