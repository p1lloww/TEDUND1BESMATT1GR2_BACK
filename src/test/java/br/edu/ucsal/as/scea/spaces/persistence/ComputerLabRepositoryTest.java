package br.edu.ucsal.as.scea.spaces.persistence;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Computer lab data against the real PostgreSQL (ESP-02, RF026, RN014): what only the database
 * guarantees. Each test runs in a transaction that is rolled back at the end.
 */
@SpringBootTest
@Transactional
class ComputerLabRepositoryTest {

    @Autowired
    private SpaceRepository spaces;

    @Autowired
    private ComputerLabRepository labs;

    @Autowired
    private ComputerTypeRepository types;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void theListStartsWithTheInitialTypes() {
        assertThat(types.findByStatusOrderByNameAsc(SpaceStatus.ACTIVE))
                .extracting(ComputerType::getName)
                .contains("All-in-one", "Desktop", "Notebook", "Thin client", "Workstation");
    }

    @Test
    void marksALaboratoryWithTheSameIdAndTheDefaultSpaceType() {
        // The entity does not map space_type: the insert relies on DEFAULT 'LABORATORY' of the table.
        Space lab = spaces.saveAndFlush(space("LAB-90", SpaceType.LABORATORY));
        ComputerType desktop = types.findByStatusOrderByNameAsc(SpaceStatus.ACTIVE).getFirst();

        labs.saveAndFlush(ComputerLab.mark(lab, desktop));

        assertThat(labs.findById(lab.getId())).map(saved -> saved.getComputerType().getId()).contains(desktop.getId());
        assertThat(jdbc.queryForObject("SELECT space_type FROM spaces_computer_lab WHERE space_id = ?",
                String.class, lab.getId())).isEqualTo("LABORATORY");
    }

    @Test
    void theDatabaseRefusesComputerLabDataForARoom() {
        // RN014 by the composite FK (space_id, space_type), even if the check of the entity is bypassed.
        Space room = spaces.saveAndFlush(space("SALA-90", SpaceType.ROOM));
        UUID typeId = types.findByStatusOrderByNameAsc(SpaceStatus.ACTIVE).getFirst().getId();

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO spaces_computer_lab (space_id, computer_type_id) VALUES (?, ?)", room.getId(), typeId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static Space space(String acronym, SpaceType type) {
        return Space.create(UUID.randomUUID(), acronym, "Espaço " + acronym, type, null, 30, "Bloco A",
                LocalDate.of(2026, 10, 10));
    }
}
