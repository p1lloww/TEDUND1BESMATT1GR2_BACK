package br.edu.ucsal.as.scea.requests.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.requests.persistence.Reservation;
import br.edu.ucsal.as.scea.requests.persistence.ReservationRepository;
import br.edu.ucsal.as.scea.requests.persistence.ReservationStatus;
import br.edu.ucsal.as.scea.shared.exception.ConflictException;
import br.edu.ucsal.as.scea.spaces.api.SpaceSummary;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.api.SpacesApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Two simultaneous approvals of overlapping requests against the real PostgreSQL (SOL-05, RNF025).
 *
 * <p>The first approval is held open (not committed) while the second one starts. Without the lock,
 * the second would not see the first (it is not committed yet) and both would be approved. With the
 * lock of the space and date, the second waits until the first commits, then sees it and is refused.
 *
 * <p>Academic Structure and Spaces are mocks: only the reservations and the lock are real. The
 * reservations are committed, so they are deleted at the end (the audit log stays: it is immutable).
 */
@SpringBootTest
class ReservationApprovalConcurrencyTest {

    private static final UUID REVIEWER_ACCOUNT = UUID.randomUUID();
    private static final UUID CENTER = UUID.randomUUID();
    private static final UUID SPACE = UUID.randomUUID();

    @Autowired
    private ReservationService service;
    @Autowired
    private ReservationRepository reservations;
    @Autowired
    private TransactionTemplate transaction;

    @MockitoBean
    private AcademicApi academic;
    @MockitoBean
    private SpacesApi spaces;

    private final List<UUID> created = new ArrayList<>();

    @BeforeEach
    void collaboratorOfTheCenterOfTheSpace() {
        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.of(
                new ProfessorSummary(UUID.randomUUID(), "Carla Dias", CENTER, "CCET", UUID.randomUUID())));
        when(academic.findProfessors(any())).thenReturn(Map.of());
        when(spaces.findSpace(SPACE)).thenReturn(Optional.of(new SpaceSummary(SPACE, CENTER, SpaceType.ROOM, false, true)));
    }

    @AfterEach
    void deleteTheReservations() {
        reservations.deleteAllById(created);
    }

    @Test
    void theSecondOverlappingApprovalWaitsForTheFirstAndIsRefused() throws Exception {
        LocalDate day = LocalDate.now().plusDays(30);
        UUID first = pending(day, LocalTime.of(7, 0), LocalTime.of(9, 30));
        UUID second = pending(day, LocalTime.of(9, 0), LocalTime.of(10, 0));
        CountDownLatch firstApproved = new CountDownLatch(1);
        CountDownLatch commitFirst = new CountDownLatch(1);

        CompletableFuture<Void> firstApproval = CompletableFuture.runAsync(() -> transaction.executeWithoutResult(tx -> {
            service.approve(REVIEWER_ACCOUNT, first);
            firstApproved.countDown();
            await(commitFirst);
        }));
        assertThat(firstApproved.await(10, TimeUnit.SECONDS)).isTrue();

        CompletableFuture<Void> secondApproval = CompletableFuture.runAsync(() -> service.approve(REVIEWER_ACCOUNT, second));
        Thread.sleep(1000);
        // The second approval is waiting for the lock of the space and date held by the first one.
        assertThat(secondApproval).isNotDone();

        commitFirst.countDown();
        firstApproval.get(10, TimeUnit.SECONDS);
        assertThatThrownBy(() -> secondApproval.get(10, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(ConflictException.class);

        assertThat(reservations.findById(first)).map(Reservation::getStatus).contains(ReservationStatus.APPROVED);
        assertThat(reservations.findById(second)).map(Reservation::getStatus).contains(ReservationStatus.PENDING);
    }

    @Test
    void periodsThatOnlyTouchAreBothApproved() {
        // D02: 07:00–09:30 and 09:30–11:00 do not overlap.
        LocalDate day = LocalDate.now().plusDays(31);
        UUID morning = pending(day, LocalTime.of(7, 0), LocalTime.of(9, 30));
        UUID next = pending(day, LocalTime.of(9, 30), LocalTime.of(11, 0));

        service.approve(REVIEWER_ACCOUNT, morning);
        service.approve(REVIEWER_ACCOUNT, next);

        assertThat(reservations.findAllById(List.of(morning, next))).extracting(Reservation::getStatus)
                .containsOnly(ReservationStatus.APPROVED);
    }

    private UUID pending(LocalDate day, LocalTime start, LocalTime end) {
        Reservation saved = reservations.saveAndFlush(Reservation.create(SPACE, UUID.randomUUID(), UUID.randomUUID(),
                LocalDate.now(), day, start, end));
        created.add(saved.getId());
        return saved.getId();
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
