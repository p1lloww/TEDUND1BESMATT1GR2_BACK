package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Persistence of {@link AcademicCenter}. Coordinators are saved with it (composition, DOC-01).
 * Derived queries only: always parameterized (RNF015). The list queries also load the IES, which
 * every response shows.
 */
public interface AcademicCenterRepository extends JpaRepository<AcademicCenter, UUID> {

    /** The name is unique inside the IES (uq_academic_center_name). */
    boolean existsByInstitutionIdAndNameIgnoreCase(UUID institutionId, String name);

    boolean existsByInstitutionIdAndNameIgnoreCaseAndIdNot(UUID institutionId, String name, UUID id);

    @EntityGraph(attributePaths = "institution")
    List<AcademicCenter> findAllByOrderByNameAsc();

    @EntityGraph(attributePaths = "institution")
    List<AcademicCenter> findByStatusOrderByNameAsc(RegistrationStatus status);

    @EntityGraph(attributePaths = "institution")
    List<AcademicCenter> findByInstitutionIdOrderByNameAsc(UUID institutionId);

    @EntityGraph(attributePaths = "institution")
    List<AcademicCenter> findByInstitutionIdAndStatusOrderByNameAsc(UUID institutionId, RegistrationStatus status);
}
