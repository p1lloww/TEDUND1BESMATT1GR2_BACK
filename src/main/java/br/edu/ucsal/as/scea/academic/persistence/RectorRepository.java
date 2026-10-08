package br.edu.ucsal.as.scea.academic.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistence of {@link Rector}. */
public interface RectorRepository extends JpaRepository<Rector, UUID> {

    Optional<Rector> findByInstitutionIdAndEndedAtIsNull(UUID institutionId);

    List<Rector> findByInstitutionIdInAndEndedAtIsNull(Collection<UUID> institutionIds);

    List<Rector> findByInstitutionIdOrderByStartedAtDesc(UUID institutionId);
}
