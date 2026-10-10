package br.edu.ucsal.as.scea.spaces.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** New computer type of the configurable list (D04, RF026), such as "Workstation". */
public record CreateComputerTypeRequest(@NotBlank @Size(max = 100) String name) {
}
