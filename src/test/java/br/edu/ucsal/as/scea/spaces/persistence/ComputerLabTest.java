package br.edu.ucsal.as.scea.spaces.persistence;

import br.edu.ucsal.as.scea.spaces.api.SpaceType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ComputerLabTest {

    private Space space(SpaceType type) {
        Space space = Space.create(UUID.randomUUID(), "LAB-01", "Lab", type, null, 30, "Bloco A",
                LocalDate.now());
        ReflectionTestUtils.setField(space, "id", UUID.randomUUID());
        return space;
    }

    @Test
    void marksLaboratoryWithItsId() {
        Space space = space(SpaceType.LABORATORY);
        ComputerType desktop = ComputerType.create("Desktop");
        ComputerLab lab = ComputerLab.mark(space, desktop);
        assertEquals(space.getId(), lab.getSpaceId());
        assertEquals(desktop, lab.getComputerType());
    }

    @Test
    void refusesSpaceThatIsNotLaboratory() {
        assertThrows(BusinessRuleException.class,
                () -> ComputerLab.mark(space(SpaceType.AUDITORIUM), ComputerType.create("Desktop")));
    }

    @Test
    void refusesInactiveSpace() {
        Space space = space(SpaceType.LABORATORY);
        space.deactivate("Manutenção");
        assertThrows(BusinessRuleException.class,
                () -> ComputerLab.mark(space, ComputerType.create("Desktop")));
    }

    @Test
    void requiresComputerType() {
        assertThrows(BusinessRuleException.class,
                () -> ComputerLab.mark(space(SpaceType.LABORATORY), null));
    }

    @Test
    void refusesInactiveComputerType() {
        ComputerType old = ComputerType.create("Antigo");
        old.deactivate();
        assertThrows(BusinessRuleException.class,
                () -> ComputerLab.mark(space(SpaceType.LABORATORY), old));
    }

    @Test
    void changesTheComputerType() {
        Space space = space(SpaceType.LABORATORY);
        ComputerLab lab = ComputerLab.mark(space, ComputerType.create("Desktop"));
        ComputerType notebook = ComputerType.create("Notebook");
        lab.changeComputerType(space, notebook);
        assertEquals(notebook, lab.getComputerType());
    }
}
