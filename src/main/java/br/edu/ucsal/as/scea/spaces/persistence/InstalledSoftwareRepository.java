package br.edu.ucsal.as.scea.spaces.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstalledSoftwareRepository extends JpaRepository<InstalledSoftware, UUID> {

    /** Software of a computer lab (the lab id is the id of its space), ordered by name. */
    List<InstalledSoftware> findByComputerLabSpaceIdOrderByNameAsc(UUID computerLabId);

    /** Software of several computer labs, ordered by name, with the subjects in the same query (ESP-06). */
    @EntityGraph(attributePaths = "subjects")
    List<InstalledSoftware> findByComputerLabSpaceIdInOrderByNameAsc(Collection<UUID> computerLabIds);
}
