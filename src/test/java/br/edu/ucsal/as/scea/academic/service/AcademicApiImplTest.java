package br.edu.ucsal.as.scea.academic.service;

import br.edu.ucsal.as.scea.academic.persistence.AcademicCenterRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** Public API of the Academic Structure (RN030, D26) with the repository replaced by a mock. */
@ExtendWith(MockitoExtension.class)
class AcademicApiImplTest {

    @Mock
    private AcademicCenterRepository centers;

    @InjectMocks
    private AcademicApiImpl api;

    @Test
    void findCenterInstitutionIdReturnsTheInstitutionOfTheCenter() {
        UUID centerId = UUID.randomUUID();
        UUID institutionId = UUID.randomUUID();
        when(centers.findInstitutionIdById(centerId)).thenReturn(Optional.of(institutionId));

        assertThat(api.findCenterInstitutionId(centerId)).contains(institutionId);
    }

    @Test
    void findCenterInstitutionIdIsEmptyForUnknownCenter() {
        UUID unknown = UUID.randomUUID();
        when(centers.findInstitutionIdById(unknown)).thenReturn(Optional.empty());

        assertThat(api.findCenterInstitutionId(unknown)).isEmpty();
    }
}
