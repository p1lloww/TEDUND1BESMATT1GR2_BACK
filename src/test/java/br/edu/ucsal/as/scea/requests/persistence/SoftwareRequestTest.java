package br.edu.ucsal.as.scea.requests.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Life cycle of a software installation request as the entity applies it (RN021, RN024, D03, D11). */
class SoftwareRequestTest {

    private static final UUID REVIEWER = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-10-06T12:00:00Z");

    private static SoftwareRequest pending() {
        return SoftwareRequest.create(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), LocalDate.of(2026, 3, 1));
    }

    private static SoftwareRequest approved() {
        SoftwareRequest request = pending();
        request.approve(REVIEWER, NOW);
        return request;
    }

    @Test
    void newRequestStartsPending() {
        SoftwareRequest request = pending();

        assertEquals(SoftwareRequestStatus.PENDING, request.getStatus());
        assertNull(request.getReviewedAt());
        assertNull(request.getInstalledAt());
    }

    @Test
    void approveMovesToApprovedAndRecordsTheReviewer() {
        SoftwareRequest request = pending();

        request.approve(REVIEWER, NOW);

        assertEquals(SoftwareRequestStatus.APPROVED, request.getStatus());
        assertEquals(REVIEWER, request.getReviewedByProfessorId());
        assertEquals(NOW, request.getReviewedAt());
    }

    @Test
    void rejectMovesToRejectedAndKeepsTheJustification() {
        SoftwareRequest request = pending();

        request.reject(REVIEWER, "  Licença não disponível.  ", NOW);

        assertEquals(SoftwareRequestStatus.REJECTED, request.getStatus());
        assertEquals("Licença não disponível.", request.getJustification());
    }

    @Test
    void rejectWithoutJustificationFailsAndKeepsPending() {
        for (String empty : new String[] {null, "", "   "}) {
            SoftwareRequest request = pending();

            BusinessRuleException error =
                    assertThrows(BusinessRuleException.class, () -> request.reject(REVIEWER, empty, NOW));

            assertEquals("justification", error.getField());
            assertEquals(SoftwareRequestStatus.PENDING, request.getStatus());
        }
    }

    @Test
    void cancelWhilePendingMovesToCanceled() {
        SoftwareRequest request = pending();

        request.cancel();

        assertEquals(SoftwareRequestStatus.CANCELED, request.getStatus());
    }

    @Test
    void cancelAfterApprovalFails() {
        SoftwareRequest request = approved();

        assertThrows(BusinessRuleException.class, request::cancel);

        assertEquals(SoftwareRequestStatus.APPROVED, request.getStatus());
    }

    @Test
    void installAfterApprovalRecordsTheInstallation() {
        SoftwareRequest request = approved();
        Instant installation = NOW.plusSeconds(86_400);

        request.install(installation);

        assertEquals(SoftwareRequestStatus.INSTALLED, request.getStatus());
        assertEquals(installation, request.getInstalledAt());
    }

    @Test
    void installWhilePendingFailsAndRecordsNoInstallation() {
        SoftwareRequest request = pending();

        assertThrows(BusinessRuleException.class, () -> request.install(NOW));

        assertEquals(SoftwareRequestStatus.PENDING, request.getStatus());
        assertNull(request.getInstalledAt());
    }

    @Test
    void rejectedRequestAcceptsNoOtherMove() {
        SoftwareRequest request = pending();
        request.reject(REVIEWER, "Não será instalado.", NOW);

        assertThrows(BusinessRuleException.class, () -> request.approve(REVIEWER, NOW));
        assertThrows(BusinessRuleException.class, () -> request.reject(REVIEWER, "Outra.", NOW));
        assertThrows(BusinessRuleException.class, request::cancel);
        assertThrows(BusinessRuleException.class, () -> request.install(NOW));
        assertEquals(SoftwareRequestStatus.REJECTED, request.getStatus());
    }

    @Test
    void installedRequestAcceptsNoOtherMove() {
        SoftwareRequest request = approved();
        request.install(NOW);

        assertThrows(BusinessRuleException.class, () -> request.approve(REVIEWER, NOW));
        assertThrows(BusinessRuleException.class, () -> request.reject(REVIEWER, "Tarde demais.", NOW));
        assertThrows(BusinessRuleException.class, request::cancel);
        assertThrows(BusinessRuleException.class, () -> request.install(NOW));
        assertNotNull(request.getInstalledAt());
    }
}
