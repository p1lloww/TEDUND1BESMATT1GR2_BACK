package br.edu.ucsal.as.scea.spaces.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SpaceTest {

    private Space newSpace() {
        return Space.create(UUID.randomUUID(), "LAB-01", "Laboratório 1", SpaceType.LABORATORY,
                null, 30, "Bloco A", LocalDate.of(2026, 10, 9));
    }

    @Test
    void startsActive() {
        Space s = newSpace();
        assertEquals(SpaceStatus.ACTIVE, s.getStatus());
        assertTrue(s.isActive());
    }

    @Test
    void requiresType() {
        assertThrows(BusinessRuleException.class, () -> Space.create(UUID.randomUUID(), "A", "B",
                null, null, 10, "X", LocalDate.now()));
    }

    @Test
    void requiresCenter() {
        assertThrows(BusinessRuleException.class, () -> Space.create(null, "A", "B",
                SpaceType.ROOM, null, 10, "X", LocalDate.now()));
    }

    @Test
    void rejectsNonPositiveCapacity() {
        assertThrows(BusinessRuleException.class, () -> Space.create(UUID.randomUUID(), "A", "B",
                SpaceType.ROOM, null, 0, "X", LocalDate.now()));
    }

    @Test
    void updateKeepsCenterAndStatus() {
        Space s = newSpace();
        UUID center = s.getAcademicCenterId();
        s.update("AUD-01", "Auditório", SpaceType.AUDITORIUM, "Grande", 200, "Térreo");
        assertEquals(center, s.getAcademicCenterId());
        assertEquals(SpaceType.AUDITORIUM, s.getType());
        assertEquals(SpaceStatus.ACTIVE, s.getStatus());
    }

    @Test
    void deactivateRequiresReason() {
        Space s = newSpace();
        assertThrows(BusinessRuleException.class, () -> s.deactivate("  "));
        assertThrows(BusinessRuleException.class, () -> s.deactivate(null));
        assertTrue(s.isActive());
    }

    @Test
    void deactivateStoresReason() {
        Space s = newSpace();
        s.deactivate("Manutenção");
        assertEquals(SpaceStatus.INACTIVE, s.getStatus());
        assertEquals("Manutenção", s.getInactivationReason());
    }

    @Test
    void deactivateTwiceFails() {
        Space s = newSpace();
        s.deactivate("Manutenção");
        assertThrows(BusinessRuleException.class, () -> s.deactivate("Outro"));
    }
}
