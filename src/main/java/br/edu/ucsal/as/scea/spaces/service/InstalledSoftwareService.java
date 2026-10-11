package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.shared.audit.AuditEvent;
import br.edu.ucsal.as.scea.shared.audit.OperationType;
import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLab;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLabRepository;
import br.edu.ucsal.as.scea.spaces.persistence.InstalledSoftware;
import br.edu.ucsal.as.scea.spaces.persistence.InstalledSoftwareRepository;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareRequest;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareResponse;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inventory of the software installed in the computer labs (ESP-03, DOC-03).
 *
 * <p>Requirements: RF027, RN014, RN008, RN015. The rules that depend only on the software are in
 * {@link InstalledSoftware} (D24); here stay the ones that need other records (the lab, its space and
 * the scope of the collaborator), the transaction and the {@link AuditEvent} of every change (RF021).
 */
@Service
public class InstalledSoftwareService {

    private static final String INSTALLED_SOFTWARE = "InstalledSoftware";

    private final InstalledSoftwareRepository software;
    private final ComputerLabRepository computerLabs;
    private final SpaceRepository spaces;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public InstalledSoftwareService(InstalledSoftwareRepository software, ComputerLabRepository computerLabs,
                                    SpaceRepository spaces, ApplicationEventPublisher events, Clock clock) {
        this.software = software;
        this.computerLabs = computerLabs;
        this.spaces = spaces;
        this.events = events;
        this.clock = clock;
    }

    /** Software of a computer lab, ordered by name. 404 when the space is not a computer lab. */
    @Transactional(readOnly = true)
    public List<InstalledSoftwareResponse> listByLab(UUID computerLabId) {
        findLab(computerLabId);
        return software.findByComputerLabSpaceIdOrderByNameAsc(computerLabId).stream()
                .map(InstalledSoftwareService::response)
                .toList();
    }

    /** Registers a software in an active computer lab of the collaborator's own CA (RF027, RN008, RN015). */
    @Transactional
    public InstalledSoftwareResponse register(SpaceActor actor, UUID computerLabId,
                                              InstalledSoftwareRequest request) {
        ComputerLab lab = findLab(computerLabId);
        Space space = findSpace(computerLabId);
        requireOwnCenter(actor, space.getAcademicCenterId());
        if (!space.isActive()) {
            throw new BusinessRuleException("status", "O laboratório está inativo e não recebe novos vínculos.");
        }
        InstalledSoftware created = InstalledSoftware.create(lab, request.name(), request.downloadUrl(),
                request.licenseType(), request.purpose(), request.subjects(), clock.instant());

        InstalledSoftware saved = software.saveAndFlush(created);
        publish(actor, OperationType.CREATE, saved, Map.of(), values(saved));
        return response(saved);
    }

    /**
     * Changes the data and the subjects of a software of the collaborator's own CA (RF027, RN015).
     * A software of another lab than the one in the route is not found, like an unknown one.
     */
    @Transactional
    public InstalledSoftwareResponse update(SpaceActor actor, UUID computerLabId, UUID softwareId,
                                            InstalledSoftwareRequest request) {
        InstalledSoftware installed = software.findById(softwareId)
                .filter(found -> found.getComputerLab().getSpaceId().equals(computerLabId))
                .orElseThrow(() -> new ResourceNotFoundException("Software não encontrado."));
        Space space = findSpace(installed.getComputerLab().getSpaceId());
        requireOwnCenter(actor, space.getAcademicCenterId());

        Map<String, String> before = values(installed);
        installed.update(request.name(), request.downloadUrl(), request.licenseType(), request.purpose(),
                request.subjects());
        software.saveAndFlush(installed);
        publish(actor, OperationType.UPDATE, installed, before, values(installed));
        return response(installed);
    }

    // ---------------------------------------------------------------- helpers

    private ComputerLab findLab(UUID computerLabId) {
        return computerLabs.findById(computerLabId)
                .orElseThrow(() -> new ResourceNotFoundException("O espaço não é laboratório de informática."));
    }

    private Space findSpace(UUID spaceId) {
        return spaces.findById(spaceId)
                .orElseThrow(() -> new ResourceNotFoundException("Espaço não encontrado."));
    }

    /** RN015: the collaborator keeps only the spaces of the CA they are linked to. */
    private static void requireOwnCenter(SpaceActor actor, UUID centerId) {
        if (actor == null || actor.centerId() == null || !actor.centerId().equals(centerId)) {
            throw new BusinessRuleException("academicCenterId",
                    "O colaborador só mantém espaços do centro acadêmico ao qual está vinculado.");
        }
    }

    private static InstalledSoftwareResponse response(InstalledSoftware s) {
        return new InstalledSoftwareResponse(s.getId(), s.getComputerLab().getSpaceId(), s.getName(),
                s.getDownloadUrl(), s.getLicenseType(), s.getPurpose(), s.getSubjects(), s.getInstalledAt());
    }

    // ---------------------------------------------------------------- audit (RF021)

    private void publish(SpaceActor actor, OperationType type, InstalledSoftware installed,
                         Map<String, String> oldValues, Map<String, String> newValues) {
        events.publishEvent(new AuditEvent(actor.accountId(), clock.instant(), type, INSTALLED_SOFTWARE,
                installed.getId(), oldValues, newValues));
    }

    private static Map<String, String> values(InstalledSoftware s) {
        return auditMap(
                "computerLabId", s.getComputerLab().getSpaceId(),
                "name", s.getName(),
                "downloadUrl", s.getDownloadUrl(),
                "licenseType", s.getLicenseType(),
                "purpose", s.getPurpose(),
                "subjects", s.getSubjects().isEmpty() ? null : String.join("; ", s.getSubjects()));
    }

    /** Builds the audit map from key/value pairs, skipping null values ({@code Map.copyOf} rejects them). */
    private static Map<String, String> auditMap(Object... keysAndValues) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            Object value = keysAndValues[i + 1];
            if (value != null) {
                map.put((String) keysAndValues[i], Objects.toString(value));
            }
        }
        return map;
    }
}
