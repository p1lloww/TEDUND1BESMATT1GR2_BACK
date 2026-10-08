package br.edu.ucsal.as.scea.academic.service;

import br.edu.ucsal.as.scea.academic.api.AcademicApi;
import br.edu.ucsal.as.scea.academic.persistence.AcademicCenterRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/** Implementation of {@link AcademicApi}. */
@Service
class AcademicApiImpl implements AcademicApi {

    private final AcademicCenterRepository centers;

    AcademicApiImpl(AcademicCenterRepository centers) {
        this.centers = centers;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findCenterInstitutionId(UUID centerId) {
        return centers.findInstitutionIdById(centerId);
    }
}
