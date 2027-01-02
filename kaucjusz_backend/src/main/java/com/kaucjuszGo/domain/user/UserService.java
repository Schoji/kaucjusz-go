package com.kaucjuszGo.domain.user;

import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.kaucjuszGo.core.exception.UserAlreadyRegisteredException;
import com.kaucjuszGo.core.exception.UserNotRegisteredException;
import com.kaucjuszGo.domain.pet.PetEntity;
import com.kaucjuszGo.domain.user.dto.UpdateUserRequestDto;
import com.kaucjuszGo.domain.user.dto.UserProfileResponseDto;
import com.kaucjuszGo.domain.user.dto.UserRegisterRequestDto;

@Service
public class UserService {
    private final FirebaseUserService firebaseUserService;
    private final UserRepository userRepository;

    public UserService(UserRepository userRepository, FirebaseUserService firebaseUserService) {
        this.userRepository = userRepository;
        this.firebaseUserService = firebaseUserService;
    }

    private String normalizeAndValidate(String value, int min, int max, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldName + " cannot be empty");
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() < min || normalizedValue.length() > max) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    fieldName + " must be between " + min + " and " + max + " characters");
        }

        return normalizedValue;
    }

    public UserEntity getCurrentUser() {
        String firebaseUid = firebaseUserService.getCurrentUserId();

        UserEntity user = userRepository.findUserByFirebaseUid(firebaseUid)
                .orElseThrow(() -> new UserNotRegisteredException("User not found in database"));

        if (user.getDeletedAt() != null) {
            throw new UserNotRegisteredException("User account is deleted");
        }

        return user;
    }

    @Transactional
    public UserProfileResponseDto syncUser() {

        UserEntity userEntity = getCurrentUserForUpdate();

        String photoUrl = firebaseUserService.getCurrentUserPhotoUrl();

        if (photoUrl != null && !photoUrl.equals(userEntity.getPhotoUrl())){
            userEntity.setPhotoUrl(photoUrl);
            userRepository.saveAndFlush(userEntity);
        }
        return UserProfileResponseDto.fromEntity(userEntity, photoUrl);
    }

    @Transactional
    public UserProfileResponseDto registerUser(UserRegisterRequestDto requestDto) {

        String firebaseUid = firebaseUserService.getCurrentUserId();
        String email = firebaseUserService.getCurrentUserEmail();
        String photoUrl = firebaseUserService.getCurrentUserPhotoUrl();

        if (userRepository.existsByFirebaseUid(firebaseUid)) {
            throw new UserAlreadyRegisteredException(
                    "User with this Firebase ID already exists");
        }

        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is required");
        }

        String nickname = normalizeAndValidate(requestDto.getNickname(), 2, 50, "Nickname");
        String region = normalizeAndValidate(requestDto.getRegion(), 1, 50, "Region");

        UserEntity userEntity = new UserEntity();
        userEntity.setFirebaseUid(firebaseUid);
        userEntity.setEmail(email);
        userEntity.setNickname(nickname);
        userEntity.setRegion(region);
        userEntity.setPhotoUrl(photoUrl);

        PetEntity petEntity = new PetEntity();
        petEntity.setUser(userEntity);

        userEntity.setPet(petEntity);

        try {
            userRepository.saveAndFlush(userEntity);
        } catch (DataIntegrityViolationException e) {
            throw new UserAlreadyRegisteredException("Error saving user to database");
        }

        return UserProfileResponseDto.fromEntity(userEntity, photoUrl);

    }

    @Transactional
    public UserProfileResponseDto updateCurrentUser(UpdateUserRequestDto request) {
        UserEntity userEntity = getCurrentUserForUpdate();

        if (request.getNickname() != null) {
            String nickname = normalizeAndValidate(request.getNickname(), 2, 50, "Nickname");
            userEntity.setNickname(nickname);
        }

        if (request.getRegion() != null) {
            String region = normalizeAndValidate(request.getRegion(), 1, 50, "Region");
            userEntity.setRegion(region);
        }

        String photoUrl = firebaseUserService.getCurrentUserPhotoUrl();

        userEntity.setPhotoUrl(photoUrl);

        userRepository.saveAndFlush(userEntity);

        return UserProfileResponseDto.fromEntity(userEntity, photoUrl);
    }

    /**
     * Locks the row before the entity is loaded. Loading it first would keep the old
     * points in the persistence context and overwrite points awarded in the meantime.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public UserEntity getCurrentUserForUpdate() {
        UUID userId = userRepository.findActiveIdByFirebaseUid(firebaseUserService.getCurrentUserId())
                .orElseThrow(() -> new UserNotRegisteredException("User not found in database"));
        return getActiveUserForUpdate(userId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UserEntity getActiveUserForUpdate(UUID userId) {

        UserEntity user = userRepository.findByIdForUpdate(userId).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (user.getDeletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
        return user;
    }
}
