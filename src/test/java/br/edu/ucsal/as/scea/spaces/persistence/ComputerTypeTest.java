package br.edu.ucsal.as.scea.spaces.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import org.junit.jupiter.api.Test;

class ComputerTypeTest {

    @Test
    void startsActiveAndTrimsTheName() {
        ComputerType type = ComputerType.create("  Desktop ");
        assertEquals("Desktop", type.getName());
        assertTrue(type.isActive());
    }

    @Test
    void requiresName() {
        assertThrows(BusinessRuleException.class, () -> ComputerType.create(" "));
        assertThrows(BusinessRuleException.class, () -> ComputerType.create(null));
    }

    @Test
    void deactivatesOnlyOnce() {
        ComputerType type = ComputerType.create("Desktop");
        type.deactivate();
        assertFalse(type.isActive());
        assertThrows(BusinessRuleException.class, type::deactivate);
    }
}
