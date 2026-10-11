package br.edu.ucsal.as.scea.spaces.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLab;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLabRepository;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerType;
import br.edu.ucsal.as.scea.spaces.persistence.InstalledSoftware;
import br.edu.ucsal.as.scea.spaces.persistence.InstalledSoftwareRepository;
import br.edu.ucsal.as.scea.spaces.persistence.LicenseType;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceType;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Use cases of the installed software (ESP-03) with the repositories replaced by mocks: no database.
 * The rules kept by the entity are tested in {@code InstalledSoftwareTest}.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InstalledSoftwareServiceTest {

    private static final ZoneId ZONE = ZoneId.of("America/Bahia");
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 10);
    private static final UUID CENTER = UUID.randomUUID();
    private static final String URL = "https://code.visualstudio.com/download";

    @Mock
    private InstalledSoftwareRepository software;
    @Mock
    private ComputerLabRepository computerLabs;
    @Mock
    private SpaceRepository spaces;
    @Mock
    private ApplicationEventPublisher events;

    private InstalledSoftwareService service;
    private Space labSpace;
    private ComputerLab lab;

    /** Test double of the collaborator's scope (RN015). */
    private final SpaceActor collaborator = new SpaceActor(UUID.randomUUID(), CENTER);
    private final SpaceActor otherCenterCollaborator = new SpaceActor(UUID.randomUUID(), UUID.randomUUID());

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atTime(10, 0).atZone(ZONE).toInstant(), ZONE);
        service = new InstalledSoftwareService(software, computerLabs, spaces, events, clock);
        when(software.saveAndFlush(any())).thenAnswer(call -> withId(call.getArgument(0)));

        labSpace = withId(Space.create(CENTER, "LAB-01", "Laboratório 1", SpaceType.LABORATORY, null, 30,
                "Bloco A", TODAY.minusMonths(1)));
        lab = ComputerLab.mark(labSpace, ComputerType.create("Desktop"));
        when(spaces.findById(labSpace.getId())).thenReturn(Optional.of(labSpace));
        when(computerLabs.findById(labSpace.getId())).thenReturn(Optional.of(lab));
    }

    // ---------------------------------------------------------------- register

    @Test
    void registerSavesTheSoftwareWithTheMomentAndPublishesCreate() {
        InstalledSoftwareResponse response = service.register(collaborator, labSpace.getId(), request("VS Code"));

        assertThat(response.id()).isNotNull();
        assertThat(response.computerLabId()).isEqualTo(labSpace.getId());
        assertThat(response.licenseType()).isEqualTo(LicenseType.FREE);
        assertThat(response.subjects()).containsExactly("Algoritmos", "Banco de Dados");
        assertThat(response.installedAt()).isNotNull();
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.CREATE);
        assertThat(event.entityType()).isEqualTo("InstalledSoftware");
        assertThat(event.userId()).isEqualTo(collaborator.accountId());
        assertThat(event.newValues()).containsEntry("name", "VS Code").containsEntry("licenseType", "FREE")
                .containsEntry("subjects", "Algoritmos; Banco de Dados");
    }

    @Test
    void registerRefusesSpaceThatIsNotAComputerLab() {
        UUID room = UUID.randomUUID();
        when(computerLabs.findById(room)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(collaborator, room, request("VS Code")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("O espaço não é laboratório de informática.");
        verify(software, never()).saveAndFlush(any());
    }

    @Test
    void registerRefusesLabOfAnotherCenter() {
        // RN015
        assertThatThrownBy(() -> service.register(otherCenterCollaborator, labSpace.getId(), request("VS Code")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        verify(software, never()).saveAndFlush(any());
    }

    @Test
    void inactiveLabDoesNotReceiveNewSoftware() {
        // RN008
        labSpace.deactivate("Manutenção");

        assertThatThrownBy(() -> service.register(collaborator, labSpace.getId(), request("VS Code")))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessage("O laboratório está inativo e não recebe novos vínculos.");
        verify(software, never()).saveAndFlush(any());
    }

    @Test
    void registerRefusesMissingLicenseType() {
        // RN014
        InstalledSoftwareRequest noType = new InstalledSoftwareRequest("VS Code", URL, null, "Programação",
                List.of());

        assertThatThrownBy(() -> service.register(collaborator, labSpace.getId(), noType))
                .isInstanceOf(BusinessRuleException.class);
        verify(events, never()).publishEvent(any());
    }

    // ---------------------------------------------------------------- update

    @Test
    void updatePublishesOldAndNewValues() {
        InstalledSoftware installed = existingSoftware("VS Code");

        InstalledSoftwareResponse response = service.update(collaborator, labSpace.getId(), installed.getId(),
                new InstalledSoftwareRequest("Visual Studio", "https://visualstudio.microsoft.com/downloads",
                        LicenseType.PROPRIETARY, "IDE", List.of("Engenharia de Software")));

        assertThat(response.name()).isEqualTo("Visual Studio");
        assertThat(response.licenseType()).isEqualTo(LicenseType.PROPRIETARY);
        assertThat(response.subjects()).containsExactly("Engenharia de Software");
        AuditEvent event = capturedEvent();
        assertThat(event.operationType()).isEqualTo(OperationType.UPDATE);
        assertThat(event.oldValues()).containsEntry("name", "VS Code").containsEntry("licenseType", "FREE");
        assertThat(event.newValues()).containsEntry("name", "Visual Studio")
                .containsEntry("licenseType", "PROPRIETARY");
    }

    @Test
    void updateRefusesSoftwareOfAnotherCenter() {
        // RN015
        InstalledSoftware installed = existingSoftware("VS Code");

        assertThatThrownBy(() -> service.update(otherCenterCollaborator, labSpace.getId(), installed.getId(), request("Outro")))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(installed.getName()).isEqualTo("VS Code");
        verify(events, never()).publishEvent(any());
    }

    @Test
    void unknownSoftwareReturnsNotFound() {
        UUID unknown = UUID.randomUUID();
        when(software.findById(unknown)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(collaborator, labSpace.getId(), unknown, request("VS Code")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Software não encontrado.");
    }

    @Test
    void softwareOfAnotherLabIsNotFound() {
        // The route names the lab: a software of another lab is treated as unknown.
        InstalledSoftware installed = existingSoftware("VS Code");

        assertThatThrownBy(() -> service.update(collaborator, UUID.randomUUID(), installed.getId(), request("Outro")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Software não encontrado.");
        assertThat(installed.getName()).isEqualTo("VS Code");
        verify(events, never()).publishEvent(any());
    }

    // ---------------------------------------------------------------- list

    @Test
    void listByLabReturnsTheSoftwareOfTheLab() {
        InstalledSoftware installed = existingSoftware("VS Code");
        when(software.findByComputerLabSpaceIdOrderByNameAsc(labSpace.getId())).thenReturn(List.of(installed));

        assertThat(service.listByLab(labSpace.getId())).extracting(InstalledSoftwareResponse::name)
                .containsExactly("VS Code");
    }

    @Test
    void listingASpaceThatIsNotAComputerLabIsNotFound() {
        UUID room = UUID.randomUUID();
        when(computerLabs.findById(room)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.listByLab(room))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("O espaço não é laboratório de informática.");
    }

    // ---------------------------------------------------------------- helpers

    private static InstalledSoftwareRequest request(String name) {
        return new InstalledSoftwareRequest(name, URL, LicenseType.FREE, "Programação",
                List.of("Algoritmos", "Banco de Dados"));
    }

    private InstalledSoftware existingSoftware(String name) {
        InstalledSoftware installed = withId(InstalledSoftware.create(lab, name, URL, LicenseType.FREE,
                "Programação", List.of("Algoritmos"), TODAY.atStartOfDay(ZONE).toInstant()));
        when(software.findById(installed.getId())).thenReturn(Optional.of(installed));
        return installed;
    }

    /** Simulates the id that JPA would generate. */
    private static <T> T withId(T entity) {
        if (ReflectionTestUtils.getField(entity, "id") == null) {
            ReflectionTestUtils.setField(entity, "id", UUID.randomUUID());
        }
        return entity;
    }

    private AuditEvent capturedEvent() {
        ArgumentCaptor<AuditEvent> captor = ArgumentCaptor.forClass(AuditEvent.class);
        verify(events).publishEvent(captor.capture());
        return captor.getValue();
    }
}
