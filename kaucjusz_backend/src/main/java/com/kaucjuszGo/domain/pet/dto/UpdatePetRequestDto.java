package com.kaucjuszGo.domain.pet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdatePetRequestDto {
    @NotBlank
    @Size(max = 50, message = "Name must be at most 50 characters")
    private String name;
}
