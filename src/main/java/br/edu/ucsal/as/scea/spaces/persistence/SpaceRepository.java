package br.edu.ucsal.as.scea.spaces.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpaceRepository extends JpaRepository<Space, UUID> {

    boolean existsByAcademicCenterIdAndAcronym(UUID academicCenterId, String acronym);

    boolean existsByAcademicCenterIdAndAcronymAndIdNot(UUID academicCenterId, String acronym, UUID id);

    boolean existsByAcademicCenterIdAndStatus(UUID academicCenterId, SpaceStatus status);

    List<Space> findByAcademicCenterIdOrderByAcronym(UUID academicCenterId);
}
