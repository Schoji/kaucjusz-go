package com.kaucjuszGo.domain.pet.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter 
@Setter 
public class PetSyncRequestDto {
    @NotEmpty
    @Size(min = 1, max = 50)
    @Valid
    private List<@NotNull @Valid PetSyncActionRequestDto> actions;
}
