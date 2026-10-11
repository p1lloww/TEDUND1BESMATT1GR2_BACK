package br.edu.ucsal.as.scea.spaces.persistence;

import br.edu.ucsal.as.scea.spaces.api.LicenseType;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class InstalledSoftwareTest {

    private static final Instant NOW = Instant.parse("2026-10-10T12:00:00Z");
    private static final String URL = "https://code.visualstudio.com/download";

    private ComputerLab lab;

    @BeforeEach
    void setUp() {
        Space space = Space.create(UUID.randomUUID(), "LAB-01", "Laboratório 1", SpaceType.LABORATORY, null, 30,
                "Bloco A", LocalDate.of(2026, 10, 1));
        ReflectionTestUtils.setField(space, "id", UUID.randomUUID());
        lab = ComputerLab.mark(space, ComputerType.create("Desktop"));
    }

    private InstalledSoftware create(String name, String url, LicenseType license, String purpose,
                                     List<String> subjects) {
        return InstalledSoftware.create(lab, name, url, license, purpose, subjects, NOW);
    }

    @Test
    void createKeepsTheDataAndTheInstallationMoment() {
        InstalledSoftware s = create("  VS Code ", URL, LicenseType.FREE, "Programação", List.of("Algoritmos"));

        assertThat(s.getName()).isEqualTo("VS Code");
        assertThat(s.getDownloadUrl()).isEqualTo(URL);
        assertThat(s.getLicenseType()).isEqualTo(LicenseType.FREE);
        assertThat(s.getPurpose()).isEqualTo("Programação");
        assertThat(s.getSubjects()).containsExactly("Algoritmos");
        assertThat(s.getInstalledAt()).isEqualTo(NOW);
        assertThat(s.getComputerLab()).isSameAs(lab);
    }

    @Test
    void licenseTypeIsRequired() {
        // RN014
        assertThatThrownBy(() -> create("VS Code", URL, null, "Programação", List.of()))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O tipo do software é obrigatório (Proprietário ou Software Livre).");
    }

    @Test
    void nameAndPurposeAreRequired() {
        assertThatThrownBy(() -> create(" ", URL, LicenseType.FREE, "Programação", List.of()))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> create("VS Code", URL, LicenseType.FREE, null, List.of()))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void downloadUrlMustBeAnHttpOrHttpsAddress() {
        for (String bad : new String[] {null, " ", "vscode", "ftp://servidor/arquivo", "https://", "http://a b.com"}) {
            assertThatThrownBy(() -> create("VS Code", bad, LicenseType.FREE, "Programação", List.of()))
                    .as("url: %s", bad)
                    .isInstanceOf(BusinessRuleException.class);
        }
        assertThat(create("VS Code", "HTTP://exemplo.com/download", LicenseType.FREE, "Programação", List.of())
                .getDownloadUrl()).isEqualTo("HTTP://exemplo.com/download");
    }

    @Test
    void subjectsAreTrimmedWithoutBlanksOrRepeatedNames() {
        InstalledSoftware s = create("VS Code", URL, LicenseType.FREE, "Programação",
                Arrays.asList(" Algoritmos ", "", null, "algoritmos", "Banco de Dados"));

        assertThat(s.getSubjects()).containsExactly("Algoritmos", "Banco de Dados");
    }

    @Test
    void subjectsAreOptional() {
        assertThat(create("VS Code", URL, LicenseType.FREE, "Programação", null).getSubjects()).isEmpty();
    }

    @Test
    void subjectOver150CharactersIsRefused() {
        String tooLong = "x".repeat(151);
        assertThatThrownBy(() -> create("VS Code", URL, LicenseType.FREE, "Programação", List.of(tooLong)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void updateReplacesTheDataAndTheSubjectsButNotTheMoment() {
        InstalledSoftware s = create("VS Code", URL, LicenseType.FREE, "Programação", List.of("Algoritmos"));

        s.update("Visual Studio", "https://visualstudio.microsoft.com/downloads", LicenseType.PROPRIETARY,
                "IDE", List.of("Engenharia de Software", "Banco de Dados"));

        assertThat(s.getName()).isEqualTo("Visual Studio");
        assertThat(s.getLicenseType()).isEqualTo(LicenseType.PROPRIETARY);
        assertThat(s.getSubjects()).containsExactly("Engenharia de Software", "Banco de Dados");
        assertThat(s.getInstalledAt()).isEqualTo(NOW);
        assertThat(s.getComputerLab()).isSameAs(lab);
    }

    @Test
    void invalidUpdateKeepsTheOldData() {
        InstalledSoftware s = create("VS Code", URL, LicenseType.FREE, "Programação", List.of("Algoritmos"));

        assertThatThrownBy(() -> s.update("Visual Studio", URL, null, "IDE", List.of("Outra")))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(s.getName()).isEqualTo("VS Code");
        assertThat(s.getSubjects()).containsExactly("Algoritmos");
    }
}
