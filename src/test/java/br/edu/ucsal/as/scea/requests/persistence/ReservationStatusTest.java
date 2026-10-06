package br.edu.ucsal.as.scea.requests.persistence;

import static br.edu.ucsal.as.scea.requests.persistence.ReservationStatus.APPROVED;
import static br.edu.ucsal.as.scea.requests.persistence.ReservationStatus.CANCELED;
import static br.edu.ucsal.as.scea.requests.persistence.ReservationStatus.FINISHED;
import static br.edu.ucsal.as.scea.requests.persistence.ReservationStatus.PENDING;
import static br.edu.ucsal.as.scea.requests.persistence.ReservationStatus.REJECTED;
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

/** State machine of the space reservation (RN024, D11). */
class ReservationStatusTest {

    /** The whole life cycle, written out: any pair not listed here is invalid. */
    private static final Map<ReservationStatus, Set<ReservationStatus>> ALLOWED = Map.of(
            PENDING, EnumSet.of(APPROVED, REJECTED, CANCELED),
            APPROVED, EnumSet.of(FINISHED),
            REJECTED, EnumSet.noneOf(ReservationStatus.class),
            CANCELED, EnumSet.noneOf(ReservationStatus.class),
            FINISHED, EnumSet.noneOf(ReservationStatus.class));

    @ParameterizedTest
    @EnumSource(ReservationStatus.class)
    void allowsExactlyTheTransitionsOfTheLifeCycle(ReservationStatus from) {
        for (ReservationStatus to : ReservationStatus.values()) {
            assertEquals(ALLOWED.get(from).contains(to), from.canTransitionTo(to), from + " -> " + to);
        }
    }

    @ParameterizedTest
    @EnumSource(ReservationStatus.class)
    void refusesEveryOtherTransitionWithABusinessError(ReservationStatus from) {
        for (ReservationStatus to : ReservationStatus.values()) {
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
        for (ReservationStatus status : new ReservationStatus[] {REJECTED, CANCELED, FINISHED}) {
            assertTrue(status.allowedTargets().isEmpty(), status.name());
        }
    }

    @Test
    void everyStatusHasALabelInPortuguese() {
        assertEquals("Pendente", PENDING.label());
        assertEquals("Finalizada", FINISHED.label());
    }
}
