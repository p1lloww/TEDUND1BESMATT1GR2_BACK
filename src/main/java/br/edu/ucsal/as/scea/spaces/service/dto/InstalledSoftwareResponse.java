package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.persistence.LicenseType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InstalledSoftwareResponse(UUID id, UUID computerLabId, String name, String downloadUrl,
                                        LicenseType licenseType, String purpose, List<String> subjects,
                                        Instant installedAt) {
}
