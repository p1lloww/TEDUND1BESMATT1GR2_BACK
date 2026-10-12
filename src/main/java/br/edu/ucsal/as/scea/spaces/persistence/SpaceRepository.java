package br.edu.ucsal.as.scea.spaces.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

/** Persistence of {@link Space}. Derived queries only: always parameterized (RNF015). */
public interface SpaceRepository extends JpaRepository<Space, UUID> {

    /** The acronym is unique inside the CA, ignoring case (uq_spaces_space_acronym). */
    boolean existsByAcademicCenterIdAndAcronymIgnoreCase(UUID academicCenterId, String acronym);

    boolean existsByAcademicCenterIdAndAcronymIgnoreCaseAndIdNot(UUID academicCenterId, String acronym, UUID id);

    /** Active spaces of a CA, which block its deactivation (D28). */
    boolean existsByAcademicCenterIdAndStatus(UUID academicCenterId, SpaceStatus status);

    List<Space> findByAcademicCenterIdOrderByAcronymAsc(UUID academicCenterId);

    /** Ids of every space of the CA, active or not (SOL-04). */
    @Query("select s.id from Space s where s.academicCenterId = :academicCenterId")
    List<UUID> findIdsByAcademicCenterId(UUID academicCenterId);
}
