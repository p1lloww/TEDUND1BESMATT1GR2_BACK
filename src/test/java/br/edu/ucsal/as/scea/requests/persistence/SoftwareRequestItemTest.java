package br.edu.ucsal.as.scea.requests.persistence;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Fields of a requested software (RF044, RN014). */
class SoftwareRequestItemTest {

    @Test
    void createsAnItemWithNormalizedRequiredFields() {
        SoftwareRequestItem item = SoftwareRequestItem.create("  VS Code  ",
                " https://code.visualstudio.com/download ", LicenseType.FREE, " Programação ");

        assertThat(item.getSoftwareName()).isEqualTo("VS Code");
        assertThat(item.getDownloadUrl()).isEqualTo("https://code.visualstudio.com/download");
        assertThat(item.getLicenseType()).isEqualTo(LicenseType.FREE);
        assertThat(item.getPurpose()).isEqualTo("Programação");
    }

    @Test
    void refusesMissingLicenseType() {
        assertThatThrownBy(() -> SoftwareRequestItem.create("IDE", "https://example.com/ide", null, "Aulas"))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("field").isEqualTo("licenseType");
    }

    @Test
    void refusesInvalidDownloadUrl() {
        assertThatThrownBy(() -> SoftwareRequestItem.create("IDE", "arquivo-local", LicenseType.PROPRIETARY,
                "Aulas"))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("field").isEqualTo("downloadUrl");
    }
}
