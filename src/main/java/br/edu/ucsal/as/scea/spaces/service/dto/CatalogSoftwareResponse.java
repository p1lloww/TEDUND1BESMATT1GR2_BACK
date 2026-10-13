package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.api.LicenseType;

import java.util.List;
import java.util.UUID;

/** Software installed in a computer lab, as the user sees it when choosing a space (ESP-06, RF038). */
public record CatalogSoftwareResponse(UUID id, String name, String downloadUrl, LicenseType licenseType,
                                      String purpose, List<String> subjects) {
}
