package br.edu.ucsal.as.scea.spaces.service;

import br.edu.ucsal.as.scea.shared.exception.BusinessRuleException;
import br.edu.ucsal.as.scea.shared.exception.ResourceNotFoundException;
import br.edu.ucsal.as.scea.spaces.api.NewInstalledSoftware;
import br.edu.ucsal.as.scea.spaces.api.SpaceReportData;
import br.edu.ucsal.as.scea.spaces.api.SpaceSummary;
import br.edu.ucsal.as.scea.spaces.api.SpacesApi;
import br.edu.ucsal.as.scea.spaces.persistence.ComputerLabRepository;
import br.edu.ucsal.as.scea.spaces.persistence.Space;
import br.edu.ucsal.as.scea.spaces.persistence.SpaceRepository;
import br.edu.ucsal.as.scea.spaces.service.dto.InstalledSoftwareRequest;
import java.util.List;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Implementation of {@link SpacesApi}. */
@Service
class SpacesApiImpl implements SpacesApi {

    private final SpaceRepository spaces;
    private final ComputerLabRepository computerLabs;
    private final InstalledSoftwareService installedSoftware;

    SpacesApiImpl(SpaceRepository spaces, ComputerLabRepository computerLabs,
                  InstalledSoftwareService installedSoftware) {
        this.spaces = spaces;
        this.computerLabs = computerLabs;
        this.installedSoftware = installedSoftware;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SpaceSummary> findSpace(UUID spaceId) {
        return spaces.findById(spaceId)
                .map(space -> new SpaceSummary(space.getId(), space.getAcademicCenterId(), space.getType(),
                        computerLabs.existsById(space.getId()), space.isActive()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UUID> findSpaceIdsOfCenter(UUID centerId) {
        return spaces.findIdsByAcademicCenterId(centerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SpaceReportData> reportSpacesOfCenter(UUID centerId) {
        return spaces.findByAcademicCenterIdOrderByAcronymAsc(centerId).stream()
                .map(SpacesApiImpl::reportData)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SpaceReportData> reportSpaces(Collection<UUID> spaceIds) {
        if (spaceIds == null || spaceIds.isEmpty()) {
            return List.of();
        }
        return spaces.findAllById(spaceIds).stream()
                .sorted(Comparator.comparing(Space::getAcronym))
                .map(SpacesApiImpl::reportData)
                .toList();
    }

    private static SpaceReportData reportData(Space space) {
        return new SpaceReportData(space.getId(), space.getAcademicCenterId(), space.getAcronym(),
                space.getName(), space.getType(), space.getDescription(), space.getCapacity(),
                space.getLocation(), space.getRegisteredAt(), space.getStatus().name(),
                space.isActive() ? "Ativo" : "Inativo", space.getInactivationReason());
    }

    /**
     * The scope of the collaborator (RN015) was already checked by Requests, so the registration runs
     * with the CA of the lab itself and only the account is taken from the caller.
     */
    @Override
    @Transactional
    public void registerInstalledSoftware(UUID accountId, UUID computerLabId, NewInstalledSoftware software) {
        if (software == null) {
            throw new BusinessRuleException("software", "Informe os dados do software.");
        }
        Space space = spaces.findById(computerLabId)
                .orElseThrow(() -> new ResourceNotFoundException("Espaço não encontrado."));
        SpaceActor actor = new SpaceActor(accountId, space.getAcademicCenterId());
        installedSoftware.register(actor, computerLabId, new InstalledSoftwareRequest(software.name(),
                software.downloadUrl(), software.licenseType(), software.purpose(), software.subjects()));
    }
}
