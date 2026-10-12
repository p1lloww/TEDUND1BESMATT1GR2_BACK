package br.edu.ucsal.as.scea.requests.service.dto;

import br.edu.ucsal.as.scea.spaces.api.LicenseType;

import java.util.UUID;

/** One software in an installation request. */
public record SoftwareItemResponse(UUID id, String softwareName, String downloadUrl,
                                   LicenseType licenseType, String purpose) {
}
