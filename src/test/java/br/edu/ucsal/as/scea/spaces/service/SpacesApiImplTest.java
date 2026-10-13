package br.edu.ucsal.as.scea.spaces.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.api.LicenseType;
import br.edu.ucsal.as.scea.spaces.api.NewInstalledSoftware;
import br.edu.ucsal.as.scea.spaces.api.SpaceReportData;
import br.edu.ucsal.as.scea.spaces.api.SpaceSummary;
import br.edu.ucsal.as.scea.spaces.api.SpaceType;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLabRepository;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/** Public API of Spaces (ESP-04) with the repositories and the inventory service replaced by mocks. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SpacesApiImplTest {

    private static final UUID CENTER = UUID.randomUUID();

    @Mock
    private SpaceRepository spaces;
    @Mock
    private ComputerLabRepository computerLabs;
    @Mock
    private InstalledSoftwareService installedSoftware;

    private SpacesApiImpl api;

    @BeforeEach
    void setUp() {
        api = new SpacesApiImpl(spaces, computerLabs, installedSoftware);
    }

    private Space existingSpace(SpaceType type) {
        Space space = Space.create(CENTER, "ESP-01", "Espaço 1", type, null, 30, "Bloco A",
                LocalDate.of(2026, 10, 1));
        ReflectionTestUtils.setField(space, "id", UUID.randomUUID());
        when(spaces.findById(space.getId())).thenReturn(Optional.of(space));
        return space;
    }

    // ---------------------------------------------------------------- findSpace

    @Test
    void findSpaceReturnsTheSummaryOfAnActiveRoom() {
        Space room = existingSpace(SpaceType.ROOM);

        SpaceSummary summary = api.findSpace(room.getId()).orElseThrow();

        assertThat(summary.id()).isEqualTo(room.getId());
        assertThat(summary.academicCenterId()).isEqualTo(CENTER);
        assertThat(summary.type()).isEqualTo(SpaceType.ROOM);
        assertThat(summary.active()).isTrue();
        assertThat(summary.computerLab()).isFalse();
    }

    @Test
    void findSpaceSaysWhenTheSpaceIsAComputerLab() {
        Space lab = existingSpace(SpaceType.LABORATORY);
        when(computerLabs.existsById(lab.getId())).thenReturn(true);

        assertThat(api.findSpace(lab.getId()).orElseThrow().computerLab()).isTrue();
    }

    @Test
    void laboratoryWithoutComputerTypeIsNotAComputerLab() {
        Space lab = existingSpace(SpaceType.LABORATORY);

        SpaceSummary summary = api.findSpace(lab.getId()).orElseThrow();

        assertThat(summary.type()).isEqualTo(SpaceType.LABORATORY);
        assertThat(summary.computerLab()).isFalse();
    }

    @Test
    void findSpaceSaysWhenTheSpaceIsInactive() {
        Space room = existingSpace(SpaceType.ROOM);
        room.deactivate("Manutenção");

        assertThat(api.findSpace(room.getId()).orElseThrow().active()).isFalse();
    }

    @Test
    void findSpaceOfUnknownIdIsEmpty() {
        UUID unknown = UUID.randomUUID();
        when(spaces.findById(unknown)).thenReturn(Optional.empty());

        assertThat(api.findSpace(unknown)).isEmpty();
    }

    // ---------------------------------------------------------------- registerInstalledSoftware

    @Test
    void registerInstalledSoftwareDelegatesWithTheCenterOfTheLabAndTheCallerAccount() {
        Space lab = existingSpace(SpaceType.LABORATORY);
        UUID account = UUID.randomUUID();
        NewInstalledSoftware software = new NewInstalledSoftware("VS Code", "https://code.visualstudio.com",
                LicenseType.FREE, "Programação", List.of("Algoritmos"));

        api.registerInstalledSoftware(account, lab.getId(), software);

        ArgumentCaptor<SpaceActor> actor = ArgumentCaptor.forClass(SpaceActor.class);
        ArgumentCaptor<InstalledSoftwareRequest> request = ArgumentCaptor.forClass(InstalledSoftwareRequest.class);
        verify(installedSoftware).register(actor.capture(), eq(lab.getId()), request.capture());
        assertThat(actor.getValue().accountId()).isEqualTo(account);
        assertThat(actor.getValue().centerId()).isEqualTo(CENTER);
        assertThat(request.getValue().name()).isEqualTo("VS Code");
        assertThat(request.getValue().licenseType()).isEqualTo(LicenseType.FREE);
        assertThat(request.getValue().subjects()).containsExactly("Algoritmos");
    }

    @Test
    void registerInstalledSoftwareInUnknownSpaceReturnsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(spaces.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> api.registerInstalledSoftware(UUID.randomUUID(), unknown,
                new NewInstalledSoftware("VS Code", "https://code.visualstudio.com", LicenseType.FREE,
                        "Programação", List.of())))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Espaço não encontrado.");
        verify(installedSoftware, never()).register(any(), any(), any());
    }

    @Test
    void registerInstalledSoftwareWithoutDataIsRefused() {
        Space lab = existingSpace(SpaceType.LABORATORY);

        assertThatThrownBy(() -> api.registerInstalledSoftware(UUID.randomUUID(), lab.getId(), null))
                .isInstanceOf(BusinessRuleException.class);
        verify(installedSoftware, never()).register(any(), any(), any());
    }

    @Test
    void findSpaceIdsOfCenterListsEverySpaceOfTheCenter() {
        // SOL-04: the pending requests of the collaborator are the ones of these spaces (RN015).
        UUID room = UUID.randomUUID();
        UUID lab = UUID.randomUUID();
        when(spaces.findIdsByAcademicCenterId(CENTER)).thenReturn(List.of(room, lab));

        assertThat(api.findSpaceIdsOfCenter(CENTER)).containsExactly(room, lab);
    }

    @Test
    void reportSpacesExposeAllRegistrationDataAndTheInactivationReason() {
        Space inactive = existingSpace(SpaceType.AUDITORIUM);
        inactive.deactivate("Reforma elétrica");
        when(spaces.findByAcademicCenterIdOrderByAcronymAsc(CENTER)).thenReturn(List.of(inactive));

        SpaceReportData report = api.reportSpacesOfCenter(CENTER).getFirst();

        assertThat(report.id()).isEqualTo(inactive.getId());
        assertThat(report.academicCenterId()).isEqualTo(CENTER);
        assertThat(report.acronym()).isEqualTo("ESP-01");
        assertThat(report.name()).isEqualTo("Espaço 1");
        assertThat(report.type()).isEqualTo(SpaceType.AUDITORIUM);
        assertThat(report.capacity()).isEqualTo(30);
        assertThat(report.location()).isEqualTo("Bloco A");
        assertThat(report.registeredAt()).isEqualTo(LocalDate.of(2026, 10, 1));
        assertThat(report.status()).isEqualTo("INACTIVE");
        assertThat(report.statusLabel()).isEqualTo("Inativo");
        assertThat(report.inactivationReason()).isEqualTo("Reforma elétrica");
    }
}
