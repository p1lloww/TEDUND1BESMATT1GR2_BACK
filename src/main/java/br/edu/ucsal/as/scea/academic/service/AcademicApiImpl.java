package br.edu.ucsal.as.scea.academic.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.persistence.AcademicCenter;
import br.edu.ucsal.as.scea.academic.persistence.AcademicCenterRepository;
import br.edu.ucsal.as.scea.academic.persistence.Professor;
import br.edu.ucsal.as.scea.academic.persistence.ProfessorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/** Implementation of {@link AcademicApi}. */
@Service
class AcademicApiImpl implements AcademicApi {

    private final AcademicCenterRepository centers;
    private final ProfessorRepository professors;

    AcademicApiImpl(AcademicCenterRepository centers, ProfessorRepository professors) {
        this.centers = centers;
        this.professors = professors;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findCenterInstitutionId(UUID centerId) {
        return centers.findInstitutionIdById(centerId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isCenterActive(UUID centerId) {
        return centers.findById(centerId).map(AcademicCenter::isActive).orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findActiveProfessorCenterId(UUID professorId) {
        return professors.findById(professorId)
                .filter(Professor::isActive)
                .map(professor -> professor.getCenter().getId());
    }
}
