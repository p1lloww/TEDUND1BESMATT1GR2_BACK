package br.edu.ucsal.as.scea.spaces.persistence;

import br.edu.ucsal.as.scea.spaces.api.LicenseType;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Software of a computer lab against the real PostgreSQL (ESP-03, RF027): the software and its
 * subjects (a table of their own) are saved, read back and replaced on edit. Each test runs in a
 * transaction that is rolled back at the end.
 */
@SpringBootTest
@Transactional
class InstalledSoftwareRepositoryTest {

    @Autowired
    private SpaceRepository spaces;

    @Autowired
    private ComputerLabRepository labs;

    @Autowired
    private ComputerTypeRepository types;

    @Autowired
    private InstalledSoftwareRepository software;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesTheSoftwareWithItsSubjectsAndReplacesThemOnEdit() {
        ComputerLab lab = computerLab("LAB-91");
        InstalledSoftware saved = software.saveAndFlush(InstalledSoftware.create(lab, "VS Code",
                "https://code.visualstudio.com/download", LicenseType.FREE, "Programação",
                List.of("Banco de Dados", "Algoritmos"), Instant.parse("2026-10-11T12:00:00Z")));
        entityManager.clear();

        InstalledSoftware loaded = software.findById(saved.getId()).orElseThrow();
        assertThat(loaded.getLicenseType()).isEqualTo(LicenseType.FREE);
        assertThat(loaded.getSubjects()).containsExactlyInAnyOrder("Algoritmos", "Banco de Dados");

        loaded.update("Visual Studio Code", "https://code.visualstudio.com/download", LicenseType.FREE,
                "Programação", List.of("Algoritmos", "Engenharia de Software"));
        software.saveAndFlush(loaded);
        entityManager.clear();

        assertThat(software.findByComputerLabSpaceIdOrderByNameAsc(lab.getSpaceId()))
                .singleElement()
                .satisfies(found -> {
                    assertThat(found.getName()).isEqualTo("Visual Studio Code");
                    assertThat(found.getSubjects()).containsExactlyInAnyOrder("Algoritmos", "Engenharia de Software");
                });
    }

    private ComputerLab computerLab(String acronym) {
        Space space = spaces.saveAndFlush(Space.create(UUID.randomUUID(), acronym, "Laboratório " + acronym,
                SpaceType.LABORATORY, null, 30, "Bloco A", LocalDate.of(2026, 10, 10)));
        ComputerType desktop = types.findByStatusOrderByNameAsc(SpaceStatus.ACTIVE).getFirst();
        return labs.saveAndFlush(ComputerLab.mark(space, desktop));
    }
}
