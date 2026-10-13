package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.api.ProfessorSummary;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.spaces.api.ReservedPeriod;
import br.edu.ucsal.as.scea.spaces.api.SpaceReservationsQuery;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLab;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLabRepository;
import br.edu.ucsal.as.scea.spaces.persistence.InstalledSoftware;
import br.edu.ucsal.as.scea.spaces.persistence.InstalledSoftwareRepository;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceStatus;
import br.edu.ucsal.as.scea.spaces.service.dto.CatalogSoftwareResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.ReservedPeriodResponse;
import br.edu.ucsal.as.scea.spaces.service.dto.SpaceCatalogResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Consultation of the active spaces by the user, before asking for a reservation or a software
 * installation (ESP-06, DOC-03).
 *
 * <p>Requirements: RF038, RN020, RN030. Decisions: D01, D18, D26, D39. The user sees only the spaces
 * of the IES of the CA of their professor: the IES comes from Academic Structure, through its public
 * API (D16). The reserved periods come from Requests through the port of Spaces (D18). Nothing is
 * changed here, so there is no audit event.
 */
@Service
public class SpaceCatalogService {

    static final String NO_PROFESSOR =
            "Sua conta não tem docente ativo vinculado e não pode registrar solicitações.";

    private final SpaceRepository spaces;
    private final ComputerLabRepository computerLabs;
    private final InstalledSoftwareRepository softwares;
    private final AcademicApi academic;
    private final SpaceReservationsQuery reservations;
    private final Clock clock;

    public SpaceCatalogService(SpaceRepository spaces, ComputerLabRepository computerLabs,
                               InstalledSoftwareRepository softwares, AcademicApi academic,
                               SpaceReservationsQuery reservations, Clock clock) {
        this.spaces = spaces;
        this.computerLabs = computerLabs;
        this.softwares = softwares;
        this.academic = academic;
        this.reservations = reservations;
        this.clock = clock;
    }

    /**
     * Active spaces of the IES of the user, ordered by acronym, with the resources of the computer
     * labs and the periods reserved from {@code from} to {@code to}.
     *
     * @param from first date of the reserved periods; today when null
     * @param to last date of the reserved periods; no limit when null
     * @throws BusinessRuleException when the account has no active professor (RN030) or {@code to}
     *     is before {@code from}
     */
    @Transactional(readOnly = true)
    public List<SpaceCatalogResponse> list(UUID accountId, LocalDate from, LocalDate to) {
        ProfessorSummary user = academic.findActiveAccountProfessor(accountId)
                .orElseThrow(() -> new BusinessRuleException(NO_PROFESSOR));
        LocalDate firstDate = from != null ? from : LocalDate.now(clock);
        if (to != null && to.isBefore(firstDate)) {
            throw new BusinessRuleException("to", "A data final não pode ser anterior à data inicial.");
        }

        List<Space> visible = spacesOfInstitution(user.institutionId());
        List<UUID> ids = visible.stream().map(Space::getId).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<UUID, ComputerLab> labs = computerLabs.findWithComputerTypeBySpaceIdIn(ids).stream()
                .collect(Collectors.toMap(ComputerLab::getSpaceId, Function.identity()));
        Map<UUID, List<CatalogSoftwareResponse>> softwaresByLab = labs.isEmpty() ? Map.of()
                : softwares.findByComputerLabSpaceIdInOrderByNameAsc(labs.keySet()).stream()
                        .collect(Collectors.groupingBy(software -> software.getComputerLab().getSpaceId(),
                                Collectors.mapping(SpaceCatalogService::software, Collectors.toList())));
        Map<UUID, List<ReservedPeriodResponse>> periodsBySpace = reservations.reservedPeriods(ids, firstDate, to)
                .stream()
                .collect(Collectors.groupingBy(ReservedPeriod::spaceId, Collectors.mapping(
                        period -> new ReservedPeriodResponse(period.usageDate(), period.startTime(),
                                period.endTime()),
                        Collectors.toList())));

        return visible.stream()
                .map(space -> {
                    ComputerLab lab = labs.get(space.getId());
                    return new SpaceCatalogResponse(space.getId(), space.getAcademicCenterId(), space.getAcronym(),
                            space.getName(), space.getType(), space.getDescription(), space.getCapacity(),
                            space.getLocation(), lab != null, lab == null ? null : lab.getComputerType().getName(),
                            softwaresByLab.getOrDefault(space.getId(), List.of()),
                            periodsBySpace.getOrDefault(space.getId(), List.of()));
                })
                .toList();
    }

    /** RN030, D26: active spaces whose CA belongs to the IES. The IES of each CA is asked only once. */
    private List<Space> spacesOfInstitution(UUID institutionId) {
        Map<UUID, Boolean> centerOfInstitution = new HashMap<>();
        return spaces.findByStatusOrderByAcronymAsc(SpaceStatus.ACTIVE).stream()
                .filter(space -> centerOfInstitution.computeIfAbsent(space.getAcademicCenterId(),
                        centerId -> Objects.equals(academic.findCenterInstitutionId(centerId).orElse(null),
                                institutionId)))
                .toList();
    }

    private static CatalogSoftwareResponse software(InstalledSoftware software) {
        return new CatalogSoftwareResponse(software.getId(), software.getName(), software.getDownloadUrl(),
                software.getLicenseType(), software.getPurpose(), software.getSubjects());
    }
}
