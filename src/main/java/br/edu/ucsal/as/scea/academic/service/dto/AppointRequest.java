package br.edu.ucsal.as.scea.academic.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Name of the person appointed as rector (RF005) or pro-rector (RF006). */
public record AppointRequest(@NotBlank @Size(max = 150) String name) {
}
