package br.edu.ucsal.as.scea.requests.persistence;

import static br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus.APPROVED;
import static br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus.CANCELED;
import static br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus.INSTALLED;
import static br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus.PENDING;
import static br.edu.ucsal.as.scea.requests.persistence.SoftwareRequestStatus.REJECTED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** State machine of the software installation request (RN024, D03, D11). */
class SoftwareRequestStatusTest {

    /** The whole life cycle, written out: any pair not listed here is invalid. */
    private static final Map<SoftwareRequestStatus, Set<SoftwareRequestStatus>> ALLOWED = Map.of(
            PENDING, EnumSet.of(APPROVED, REJECTED, CANCELED),
            APPROVED, EnumSet.of(INSTALLED),
            REJECTED, EnumSet.noneOf(SoftwareRequestStatus.class),
            CANCELED, EnumSet.noneOf(SoftwareRequestStatus.class),
            INSTALLED, EnumSet.noneOf(SoftwareRequestStatus.class));

    @ParameterizedTest
    @EnumSource(SoftwareRequestStatus.class)
    void allowsExactlyTheTransitionsOfTheLifeCycle(SoftwareRequestStatus from) {
        for (SoftwareRequestStatus to : SoftwareRequestStatus.values()) {
            assertEquals(ALLOWED.get(from).contains(to), from.canTransitionTo(to), from + " -> " + to);
        }
    }

    @ParameterizedTest
    @EnumSource(SoftwareRequestStatus.class)
    void refusesEveryOtherTransitionWithABusinessError(SoftwareRequestStatus from) {
        for (SoftwareRequestStatus to : SoftwareRequestStatus.values()) {
            if (ALLOWED.get(from).contains(to)) {
                from.requireTransitionTo(to); // must not throw
            } else {
                BusinessRuleException error =
                        assertThrows(BusinessRuleException.class, () -> from.requireTransitionTo(to), from + " -> " + to);
                assertEquals("status", error.getField());
            }
        }
    }

    @Test
    void finalStatusesHaveNoWayOut() {
        for (SoftwareRequestStatus status : new SoftwareRequestStatus[] {REJECTED, CANCELED, INSTALLED}) {
            assertTrue(status.allowedTargets().isEmpty(), status.name());
        }
    }

    @Test
    void everyStatusHasALabelInPortuguese() {
        assertEquals("Pendente", PENDING.label());
        assertEquals("Instalada", INSTALLED.label());
    }
}
