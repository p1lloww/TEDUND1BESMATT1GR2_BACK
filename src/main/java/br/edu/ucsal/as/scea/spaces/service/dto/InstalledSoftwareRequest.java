package br.edu.ucsal.as.scea.spaces.service.dto;

import br.edu.ucsal.as.scea.spaces.persistence.LicenseType;
import java.util.List;

public record InstalledSoftwareRequest(String name, String downloadUrl, LicenseType licenseType,
                                       String purpose, List<String> subjects) {
}
