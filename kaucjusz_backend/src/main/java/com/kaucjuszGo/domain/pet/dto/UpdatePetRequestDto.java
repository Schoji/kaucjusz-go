package com.kaucjuszGo.domain.pet.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdatePetRequestDto {
    @NotBlank
    private String name;
}
