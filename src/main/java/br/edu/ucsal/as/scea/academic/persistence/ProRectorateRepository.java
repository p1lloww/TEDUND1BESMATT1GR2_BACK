package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence of {@link ProRectorate}. */
public interface ProRectorateRepository extends JpaRepository<ProRectorate, UUID> {

    List<ProRectorate> findByInstitutionIdOrderByNameAsc(UUID institutionId);

    Optional<ProRectorate> findByIdAndInstitutionId(UUID id, UUID institutionId);

    boolean existsByInstitutionIdAndNameIgnoreCase(UUID institutionId, String name);

    boolean existsByInstitutionIdAndNameIgnoreCaseAndIdNot(UUID institutionId, String name, UUID id);
}
