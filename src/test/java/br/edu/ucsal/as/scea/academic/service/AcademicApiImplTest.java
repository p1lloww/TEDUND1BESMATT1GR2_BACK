package br.edu.ucsal.as.scea.academic.service;

import br.edu.ucsal.as.scea.academic.persistence.AcademicCenter;
import br.edu.ucsal.as.scea.academic.persistence.AcademicCenterRepository;
import br.edu.ucsal.as.scea.academic.persistence.Institution;
import br.edu.ucsal.as.scea.academic.persistence.Professor;
import br.edu.ucsal.as.scea.academic.persistence.ProfessorRepository;
import br.edu.ucsal.as.scea.academic.persistence.RegistrationStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/** Public API of the Academic Structure (RN008, RN015, RN030, D26) with the repository replaced by a mock. */
@ExtendWith(MockitoExtension.class)
class AcademicApiImplTest {

    @Mock
    private AcademicCenterRepository centers;
    @Mock
    private ProfessorRepository professors;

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

    @Test
    void isCenterActiveFollowsTheStatusOfTheCenter() {
        Institution ucsal = new Institution("UCSal", "Universidade Católica do Salvador", "contato@ucsal.br",
                "7132038000", LocalDate.of(2025, 10, 9));
        AcademicCenter ccet = new AcademicCenter(ucsal, "CCET", "ccet@ucsal.br", "7132038100", LocalDate.of(2026, 4, 9));
        UUID centerId = UUID.randomUUID();
        when(centers.findById(centerId)).thenReturn(Optional.of(ccet));

        assertThat(api.isCenterActive(centerId)).isTrue();
        ccet.deactivate();
        assertThat(api.isCenterActive(centerId)).isFalse();
    }

    @Test
    void isCenterActiveIsFalseForUnknownCenter() {
        UUID unknown = UUID.randomUUID();
        when(centers.findById(unknown)).thenReturn(Optional.empty());

        assertThat(api.isCenterActive(unknown)).isFalse();
    }

    @Test
    void findActiveProfessorCenterIdReturnsTheCenterOfTheProfessor() {
        AcademicCenter ccet = new AcademicCenter(new Institution("UCSal", "Universidade Católica do Salvador",
                "contato@ucsal.br", "7132038000", LocalDate.of(2025, 10, 9)), "CCET", "ccet@ucsal.br", "7132038100",
                LocalDate.of(2026, 4, 9));
        UUID centerId = UUID.randomUUID();
        ReflectionTestUtils.setField(ccet, "id", centerId);
        Professor ana = new Professor("M-1", "Ana", "ana@ucsal.br", "71999990000", ccet, LocalDate.of(2026, 5, 4));
        UUID professorId = UUID.randomUUID();
        when(professors.findById(professorId)).thenReturn(Optional.of(ana));

        assertThat(api.findActiveProfessorCenterId(professorId)).contains(centerId);
        ReflectionTestUtils.setField(ana, "status", RegistrationStatus.INACTIVE);
        assertThat(api.findActiveProfessorCenterId(professorId)).isEmpty();
    }

    @Test
    void findActiveProfessorCenterIdIsEmptyForUnknownProfessor() {
        UUID unknown = UUID.randomUUID();
        when(professors.findById(unknown)).thenReturn(Optional.empty());

        assertThat(api.findActiveProfessorCenterId(unknown)).isEmpty();
    }
}
