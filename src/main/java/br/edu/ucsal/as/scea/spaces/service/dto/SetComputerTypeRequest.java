package br.edu.ucsal.as.scea.spaces.service.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/** Computer type of the lab, chosen among the active ones of the list (RF026, RN008). */
public record SetComputerTypeRequest(@NotNull UUID computerTypeId) {
}
