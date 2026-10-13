package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.ReservedPeriod;
import br.edu.ucsal.as.scea.spaces.api.SpaceReservationsQuery;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLab;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLabRepository;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerType;
import br.edu.ucsal.as.scea.spaces.persistence.InstalledSoftware;
import br.edu.ucsal.as.scea.spaces.persistence.InstalledSoftwareRepository;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.service.dto.ReservedPeriodResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceCatalogResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Consultation of spaces by the user (ESP-06, RF038) with the repositories, Academic Structure and
 * the port answered by Requests replaced by mocks: no database.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SpaceCatalogServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Bahia");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 12);
    private static final Instant NOW = TODAY.atTime(10, 0).atZone(ZONE).toInstant();
    private static final UUID ACCOUNT = UUID.randomUUID();
    private static final UUID INSTITUTION = UUID.randomUUID();
    private static final UUID CENTER = UUID.randomUUID();
    private static final UUID OTHER_CENTER_SAME_INSTITUTION = UUID.randomUUID();
    private static final UUID CENTER_OF_ANOTHER_INSTITUTION = UUID.randomUUID();

    @Mock
    private SpaceRepository spaces;
    @Mock
    private ComputerLabRepository computerLabs;
    @Mock
    private InstalledSoftwareRepository softwares;
    @Mock
    private AcademicApi academic;
    @Mock
    private SpaceReservationsQuery reservations;

    private SpaceCatalogService service;

    @BeforeEach
    void setUp() {
        service = new SpaceCatalogService(spaces, computerLabs, softwares, academic, reservations,
                Clock.fixed(NOW, ZONE));
        when(academic.findActiveAccountProfessor(ACCOUNT)).thenReturn(Optional.of(
                new ProfessorSummary(UUID.randomUUID(), "Ana Souza", CENTER, "CCET", INSTITUTION)));
        when(academic.findCenterInstitutionId(CENTER)).thenReturn(Optional.of(INSTITUTION));
        when(academic.findCenterInstitutionId(OTHER_CENTER_SAME_INSTITUTION)).thenReturn(Optional.of(INSTITUTION));
        when(academic.findCenterInstitutionId(CENTER_OF_ANOTHER_INSTITUTION))
                .thenReturn(Optional.of(UUID.randomUUID()));
    }

    @Test
    void listsTheActiveSpacesWithTypeCapacityAndLocation() {
        Space room = space(CENTER, "SALA-01", SpaceType.ROOM);
        activeSpaces(room);

        List<SpaceCatalogResponse> catalog = service.list(ACCOUNT, null, null);

        assertThat(catalog).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(room.getId());
            assertThat(item.academicCenterId()).isEqualTo(CENTER);
            assertThat(item.acronym()).isEqualTo("SALA-01");
            assertThat(item.type()).isEqualTo(SpaceType.ROOM);
            assertThat(item.capacity()).isEqualTo(30);
            assertThat(item.location()).isEqualTo("Bloco A");
            assertThat(item.computerLab()).isFalse();
            assertThat(item.computerTypeName()).isNull();
            assertThat(item.softwares()).isEmpty();
            assertThat(item.reservedPeriods()).isEmpty();
        });
        // Only ACTIVE spaces are read (RF038).
        verify(spaces).findByStatusOrderByAcronymAsc(SpaceStatus.ACTIVE);
    }

    @Test
    void userSeesOnlyTheSpacesOfTheirInstitution() {
        // RN030, D26: any CA of the same IES counts, not only the CA of the professor.
        Space own = space(CENTER, "LAB-01", SpaceType.LABORATORY);
        Space sameInstitution = space(OTHER_CENTER_SAME_INSTITUTION, "LAB-02", SpaceType.LABORATORY);
        Space sameCenterAgain = space(CENTER, "SALA-01", SpaceType.ROOM);
        Space otherInstitution = space(CENTER_OF_ANOTHER_INSTITUTION, "LAB-09", SpaceType.LABORATORY);
        activeSpaces(own, sameInstitution, otherInstitution, sameCenterAgain);

        List<SpaceCatalogResponse> catalog = service.list(ACCOUNT, null, null);

        assertThat(catalog).extracting(SpaceCatalogResponse::acronym).containsExactly("LAB-01", "LAB-02", "SALA-01");
        // The periods of the hidden space are not even asked.
        verify(reservations).reservedPeriods(List.of(own.getId(), sameInstitution.getId(), sameCenterAgain.getId()),
                TODAY, null);
        verify(academic, times(1)).findCenterInstitutionId(CENTER);
    }

    @Test
    void accountWithoutActiveProfessorDoesNotListSpaces() {
        // RN030: e.g. the initial administrator (D15).
        UUID admin = UUID.randomUUID();
        when(academic.findActiveAccountProfessor(admin)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(admin, null, null))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("Sua conta não tem docente ativo vinculado e não pode registrar solicitações.");
        verifyNoInteractions(spaces, reservations);
    }

    @Test
    void computerLabComesWithTheComputerTypeAndTheSoftwares() {
        // RF038 and the request of SOL-15: the id of the space is the computerLabId.
        Space lab = space(CENTER, "LAB-01", SpaceType.LABORATORY);
        Space plainLab = space(CENTER, "LAB-02", SpaceType.LABORATORY);
        activeSpaces(lab, plainLab);
        ComputerLab computerLab = ComputerLab.mark(lab, ComputerType.create("Desktop"));
        when(computerLabs.findWithComputerTypeBySpaceIdIn(List.of(lab.getId(), plainLab.getId())))
                .thenReturn(List.of(computerLab));
        when(softwares.findByComputerLabSpaceIdInOrderByNameAsc(Set.of(lab.getId()))).thenReturn(List.of(
                software(computerLab, "IntelliJ IDEA", LicenseType.PROPRIETARY),
                software(computerLab, "VS Code", LicenseType.FREE)));

        List<SpaceCatalogResponse> catalog = service.list(ACCOUNT, null, null);

        SpaceCatalogResponse first = catalog.get(0);
        assertThat(first.id()).isEqualTo(lab.getId());
        assertThat(first.computerLab()).isTrue();
        assertThat(first.computerTypeName()).isEqualTo("Desktop");
        assertThat(first.softwares()).extracting("name").containsExactly("IntelliJ IDEA", "VS Code");
        assertThat(first.softwares().get(1).licenseType()).isEqualTo(LicenseType.FREE);
        assertThat(first.softwares().get(1).subjects()).containsExactly("Algoritmos");
        // A LABORATORY without computer type is not a computer lab.
        assertThat(catalog.get(1).computerLab()).isFalse();
        assertThat(catalog.get(1).softwares()).isEmpty();
    }

    @Test
    void reservedPeriodsComeGroupedBySpaceWithoutTheRequester() {
        Space lab = space(CENTER, "LAB-01", SpaceType.LABORATORY);
        Space room = space(CENTER, "SALA-01", SpaceType.ROOM);
        activeSpaces(lab, room);
        when(reservations.reservedPeriods(List.of(lab.getId(), room.getId()), TODAY, null)).thenReturn(List.of(
                period(lab, TODAY, 7), period(room, TODAY.plusDays(1), 9), period(lab, TODAY.plusDays(2), 13)));

        List<SpaceCatalogResponse> catalog = service.list(ACCOUNT, null, null);

        assertThat(catalog.get(0).reservedPeriods()).containsExactly(
                new ReservedPeriodResponse(TODAY, LocalTime.of(7, 0), LocalTime.of(9, 0)),
                new ReservedPeriodResponse(TODAY.plusDays(2), LocalTime.of(13, 0), LocalTime.of(15, 0)));
        assertThat(catalog.get(1).reservedPeriods()).containsExactly(
                new ReservedPeriodResponse(TODAY.plusDays(1), LocalTime.of(9, 0), LocalTime.of(11, 0)));
    }

    @Test
    void theRangeOfThePeriodsGoesToRequests() {
        Space lab = space(CENTER, "LAB-01", SpaceType.LABORATORY);
        activeSpaces(lab);
        LocalDate day = TODAY.plusDays(5);

        service.list(ACCOUNT, day, day);

        verify(reservations).reservedPeriods(List.of(lab.getId()), day, day);
    }

    @Test
    void lastDateBeforeTheFirstIsRefused() {
        assertThatThrownBy(() -> service.list(ACCOUNT, TODAY.plusDays(2), TODAY.plusDays(1)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("A data final não pode ser anterior à data inicial.");
        // Without the first date it is today.
        assertThatThrownBy(() -> service.list(ACCOUNT, null, TODAY.minusDays(1)))
                .isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(reservations);
    }

    @Test
    void withoutVisibleSpacesNothingElseIsAsked() {
        activeSpaces(space(CENTER_OF_ANOTHER_INSTITUTION, "LAB-09", SpaceType.LABORATORY));

        assertThat(service.list(ACCOUNT, null, null)).isEmpty();
        verifyNoInteractions(computerLabs, softwares, reservations);
    }

    // ---------------------------------------------------------------- helpers

    private void activeSpaces(Space... active) {
        when(spaces.findByStatusOrderByAcronymAsc(SpaceStatus.ACTIVE)).thenReturn(List.of(active));
        when(computerLabs.findWithComputerTypeBySpaceIdIn(any())).thenReturn(List.of());
        when(reservations.reservedPeriods(any(), any(), any())).thenReturn(List.of());
    }

    private static Space space(UUID centerId, String acronym, SpaceType type) {
        Space space = Space.create(centerId, acronym, "Espaço " + acronym, type, null, 30, "Bloco A",
                TODAY.minusMonths(1));
        ReflectionTestUtils.setField(space, "id", UUID.randomUUID());
        return space;
    }

    private static InstalledSoftware software(ComputerLab lab, String name, LicenseType licenseType) {
        return InstalledSoftware.create(lab, name, "https://example.org/" + name.replace(' ', '-'), licenseType,
                "Aulas de programação", List.of("Algoritmos"), NOW);
    }

    private static ReservedPeriod period(Space space, LocalDate date, int startHour) {
        return new ReservedPeriod(UUID.randomUUID(), space.getId(), date, LocalTime.of(startHour, 0),
                LocalTime.of(startHour + 2, 0), UUID.randomUUID());
    }
}
