package br.edu.ucsal.as.scea.requests.service.dto;

import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Data of one software requested for installation (RF044, RN014). */
public record SoftwareItemRequest(
        @NotBlank @Size(max = 150) String softwareName,
        @NotBlank @Size(max = 500) String downloadUrl,
        @NotNull LicenseType licenseType,
        @NotBlank @Size(max = 500) String purpose) {
}
