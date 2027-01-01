package com.kaucjuszGo.domain.user.dto;

import java.util.UUID;

import com.kaucjuszGo.domain.user.UserEntity;
import com.kaucjuszGo.domain.user.UserRole;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UserProfileResponseDto {
    private UUID id;
    private String nickname;
    private String region;
    private String email;
    private String photoUrl;
    private UserRole role;
    private Integer currentPoints;
    private Integer lifetimePoints;
    private Integer currentStreak;

    public static UserProfileResponseDto fromEntity(UserEntity userEntity, String photoUrl) {
        UserProfileResponseDto dto = new UserProfileResponseDto();
        dto.setId(userEntity.getId());
        dto.setNickname(userEntity.getNickname());
        dto.setRegion(userEntity.getRegion());
        dto.setEmail(userEntity.getEmail());
        dto.setPhotoUrl(photoUrl);
        dto.setRole(userEntity.getRole());
        dto.setCurrentPoints(userEntity.getCurrentPoints());
        dto.setLifetimePoints(userEntity.getLifetimePoints());
        dto.setCurrentStreak(userEntity.getCurrentStreak());
        return dto;
    }
}
