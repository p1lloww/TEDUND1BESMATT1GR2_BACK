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
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * Overlap of approved reservations and simultaneous approvals against the real PostgreSQL
 * (SOL-11, RN019, RNF025, D02, D36).
 *
 * <p>The cases of overlap (total, partial, contained and the border at 09:30) are checked by the
 * approval itself, with the reservations saved in the database, and not only by the entity. The
 * approvals that really start at the same time (two or more threads released together) must leave
 * only one effective: the lock of the space and date (D36) makes the others wait, see the approved
 * one and be refused.
 *
 * <p>The scenario with an approval held open is in {@link ReservationApprovalConcurrencyTest}
 * (SOL-05). Here nothing is held: the threads compete freely, and the test is repeated.
 *
 * <p>Academic Structure and Spaces are mocks: only the reservations and the lock are real. The
 * reservations are committed, so they are deleted at the end (the audit log stays: it is immutable).
 */
@SpringBootTest
class ReservationOverlapIntegrationTest {

    private static final UUID REVIEWER_ACCOUNT = UUID.randomUUID();
    private static final UUID CENTER = UUID.randomUUID();
    private static final UUID SPACE = UUID.randomUUID();
    private static final UUID INSTITUTION = UUID.randomUUID();

    /** Each test uses its own day, far from the days of the other tests, so nothing collides. */
    private static final AtomicInteger NEXT_DAY = new AtomicInteger(200);

    @Autowired
    private ReservationService service;
    @Autowired
    private ReservationRepository reservations;

    @MockitoBean
    private AcademicApi academic;
    @MockitoBean
    private SpacesApi spaces;

    private final List<UUID> created = new ArrayList<>();

    @BeforeEach
    void collaboratorOfTheCenterOfTheSpace() {
        when(academic.findActiveAccountProfessor(REVIEWER_ACCOUNT)).thenReturn(Optional.of(
                new ProfessorSummary(UUID.randomUUID(), "Carla Dias", CENTER, "CCET", INSTITUTION)));
        when(academic.findCenterInstitutionId(CENTER)).thenReturn(Optional.of(INSTITUTION));
        when(academic.findProfessors(any())).thenReturn(Map.of());
        when(spaces.findSpace(SPACE)).thenReturn(Optional.of(new SpaceSummary(SPACE, CENTER, SpaceType.ROOM, false, true)));
    }

    @AfterEach
    void deleteTheReservations() {
        reservations.deleteAllById(created);
    }

    // ---- Overlap (RN019, D02): the approved one is 07:00–09:30 ----

    @ParameterizedTest(name = "{0}: 07:00-09:30 approved, {1}-{2} is refused")
    @CsvSource({
            "total (same period), 07:00, 09:30",
            "partial at the end, 09:00, 10:00",
            "partial at the start, 06:00, 07:30",
            "contained, 07:30, 08:00",
            "contained at the start, 07:00, 08:00",
            "contained at the end, 08:30, 09:30",
            "enclosing, 06:00, 12:00",
            "one minute inside the end, 09:29, 10:30",
            "one minute inside the start, 06:00, 07:01"
    })
    void overlappingRequestIsRefusedAndStaysPending(String kind, LocalTime start, LocalTime end) {
        LocalDate day = newDay();
        UUID approved = pending(day, LocalTime.of(7, 0), LocalTime.of(9, 30));
        UUID other = pending(day, start, end);
        service.approve(REVIEWER_ACCOUNT, approved);

        assertThatThrownBy(() -> service.approve(REVIEWER_ACCOUNT, other)).isInstanceOf(ConflictException.class);

        assertThat(statusOf(approved)).isEqualTo(ReservationStatus.APPROVED);
        assertThat(statusOf(other)).isEqualTo(ReservationStatus.PENDING);
    }

    @ParameterizedTest(name = "{0}: 07:00-09:30 approved, {1}-{2} is also approved")
    @CsvSource({
            "starts exactly when the other ends (border 09:30), 09:30, 11:00",
            "ends exactly when the other starts, 06:00, 07:00",
            "short period on the border, 09:30, 09:31",
            "well after, 14:00, 16:00"
    })
    void requestThatOnlyTouchesOrIsApartIsApproved(String kind, LocalTime start, LocalTime end) {
        LocalDate day = newDay();
        UUID approved = pending(day, LocalTime.of(7, 0), LocalTime.of(9, 30));
        UUID other = pending(day, start, end);

        service.approve(REVIEWER_ACCOUNT, approved);
        service.approve(REVIEWER_ACCOUNT, other);

        assertThat(statusOf(approved)).isEqualTo(ReservationStatus.APPROVED);
        assertThat(statusOf(other)).isEqualTo(ReservationStatus.APPROVED);
    }

    @Test
    void samePeriodInAnotherDayIsApproved() {
        UUID today = pending(newDay(), LocalTime.of(7, 0), LocalTime.of(9, 30));
        UUID nextDay = pending(newDay(), LocalTime.of(7, 0), LocalTime.of(9, 30));

        service.approve(REVIEWER_ACCOUNT, today);
        service.approve(REVIEWER_ACCOUNT, nextDay);

        assertThat(statusOf(today)).isEqualTo(ReservationStatus.APPROVED);
        assertThat(statusOf(nextDay)).isEqualTo(ReservationStatus.APPROVED);
    }

    // ---- Simultaneous approvals (RNF025, D36): the threads compete freely ----

    @RepeatedTest(10)
    void twoSimultaneousApprovalsOfOverlappingRequestsLeaveOnlyOneEffective() throws Exception {
        LocalDate day = newDay();
        UUID first = pending(day, LocalTime.of(7, 0), LocalTime.of(9, 30));
        UUID second = pending(day, LocalTime.of(9, 0), LocalTime.of(10, 0));

        List<Outcome> outcomes = approveTogether(first, second);

        assertThat(outcomes).filteredOn(Outcome::approved).hasSize(1);
        assertThat(outcomes).filteredOn(Outcome::refusedByConflict).hasSize(1);
        assertThat(approvedAmong(first, second)).hasSize(1);
        assertThat(pendingAmong(first, second)).hasSize(1);
    }

    @RepeatedTest(5)
    void fourSimultaneousApprovalsOfOverlappingRequestsLeaveOnlyOneEffective() throws Exception {
        LocalDate day = newDay();
        UUID[] requests = {
                pending(day, LocalTime.of(7, 0), LocalTime.of(9, 30)),
                pending(day, LocalTime.of(7, 0), LocalTime.of(9, 30)),
                pending(day, LocalTime.of(8, 0), LocalTime.of(10, 0)),
                pending(day, LocalTime.of(9, 0), LocalTime.of(11, 0))
        };

        List<Outcome> outcomes = approveTogether(requests);

        assertThat(outcomes).filteredOn(Outcome::approved).hasSize(1);
        assertThat(outcomes).filteredOn(Outcome::refusedByConflict).hasSize(3);
        assertThat(approvedAmong(requests)).hasSize(1);
        assertThat(pendingAmong(requests)).hasSize(3);
    }

    @RepeatedTest(5)
    void twoSimultaneousApprovalsOfPeriodsThatOnlyTouchAreBothEffective() throws Exception {
        // D02: 07:00–09:30 and 09:30–11:00 do not overlap, so the lock only serializes them.
        LocalDate day = newDay();
        UUID morning = pending(day, LocalTime.of(7, 0), LocalTime.of(9, 30));
        UUID next = pending(day, LocalTime.of(9, 30), LocalTime.of(11, 0));

        List<Outcome> outcomes = approveTogether(morning, next);

        assertThat(outcomes).allMatch(Outcome::approved);
        assertThat(approvedAmong(morning, next)).hasSize(2);
    }

    // ---- Helpers ----

    private record Outcome(Throwable failure) {
        boolean approved() {
            return failure == null;
        }

        boolean refusedByConflict() {
            return failure instanceof ConflictException;
        }
    }

    /** Approves all the requests at the same time: every thread waits for the others, then starts. */
    private List<Outcome> approveTogether(UUID... requests) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(requests.length);
        try {
            CountDownLatch ready = new CountDownLatch(requests.length);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Outcome>> futures = new ArrayList<>();
            for (UUID request : requests) {
                Callable<Outcome> approval = () -> {
                    ready.countDown();
                    if (!go.await(10, TimeUnit.SECONDS)) {
                        // Without the signal the thread would start alone and the test would not be simultaneous.
                        throw new IllegalStateException("The approvals were not released together");
                    }
                    try {
                        service.approve(REVIEWER_ACCOUNT, request);
                        return new Outcome(null);
                    } catch (RuntimeException ex) {
                        return new Outcome(ex);
                    }
                };
                futures.add(pool.submit(approval));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            List<Outcome> outcomes = new ArrayList<>();
            for (Future<Outcome> future : futures) {
                outcomes.add(result(future));
            }
            return outcomes;
        } finally {
            pool.shutdownNow();
        }
    }

    private static Outcome result(Future<Outcome> future) throws Exception {
        try {
            return future.get(30, TimeUnit.SECONDS);
        } catch (ExecutionException ex) {
            throw new AssertionError("The approval failed outside the rules of the service", ex.getCause());
        }
    }

    private List<Reservation> approvedAmong(UUID... ids) {
        return reservations.findAllById(List.of(ids)).stream()
                .filter(r -> r.getStatus() == ReservationStatus.APPROVED).toList();
    }

    private List<Reservation> pendingAmong(UUID... ids) {
        return reservations.findAllById(List.of(ids)).stream()
                .filter(r -> r.getStatus() == ReservationStatus.PENDING).toList();
    }

    private ReservationStatus statusOf(UUID id) {
        return reservations.findById(id).orElseThrow().getStatus();
    }

    private static LocalDate newDay() {
        return LocalDate.now().plusDays(NEXT_DAY.getAndIncrement());
    }

    private UUID pending(LocalDate day, LocalTime start, LocalTime end) {
        Reservation saved = reservations.saveAndFlush(Reservation.create(SPACE, UUID.randomUUID(), CENTER,
                LocalDate.now(), day, start, end));
        created.add(saved.getId());
        return saved.getId();
    }
}
