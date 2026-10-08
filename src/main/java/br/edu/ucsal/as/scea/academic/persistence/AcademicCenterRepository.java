package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence of {@link AcademicCenter}. Coordinators are saved with it (composition, DOC-01).
 * Derived or JPQL queries with bound parameters only (RNF015). The list queries also load the IES, which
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

    /** IES of the CA without loading the CA (AcademicApi, RN030, D26). */
    @Query("select c.institution.id from AcademicCenter c where c.id = :centerId")
    Optional<UUID> findInstitutionIdById(@Param("centerId") UUID centerId);
}
