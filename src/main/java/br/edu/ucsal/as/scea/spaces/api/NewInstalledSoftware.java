package br.edu.ucsal.as.scea.spaces.api;

import java.util.List;

/** Software that Requests asks Spaces to add to the inventory of a computer lab (RF036). */
public record NewInstalledSoftware(String name, String downloadUrl, LicenseType licenseType,
                                   String purpose, List<String> subjects) {
}
