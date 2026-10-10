package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Persistence of {@link Course}. Coordinators are saved with it (composition, DOC-01).
 * Derived queries only: always parameterized (RNF015). The list queries also load the CA, which
 * every response shows.
 */
public interface CourseRepository extends JpaRepository<Course, UUID> {

    /** The acronym is unique inside the CA (uq_academic_course_acronym). */
    boolean existsByCenterIdAndAcronymIgnoreCase(UUID centerId, String acronym);

    boolean existsByCenterIdAndAcronymIgnoreCaseAndIdNot(UUID centerId, String acronym, UUID id);

    /** Active courses of a CA, which block its deactivation (D28). */
    long countByCenterIdAndStatus(UUID centerId, RegistrationStatus status);

    @EntityGraph(attributePaths = "center")
    List<Course> findAllByOrderByAcronymAsc();

    @EntityGraph(attributePaths = "center")
    List<Course> findByStatusOrderByAcronymAsc(RegistrationStatus status);

    @EntityGraph(attributePaths = "center")
    List<Course> findByCenterIdOrderByAcronymAsc(UUID centerId);

    @EntityGraph(attributePaths = "center")
    List<Course> findByCenterIdAndStatusOrderByAcronymAsc(UUID centerId, RegistrationStatus status);
}
