package br.edu.ucsal.as.scea.requests.service.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/** Fields supplied by the user when creating or editing a software request (RF044, RF045). */
public record SoftwareRequestInput(
        @NotNull UUID computerLabId,
        @NotEmpty List<@NotNull @Valid SoftwareItemRequest> items) {
}
